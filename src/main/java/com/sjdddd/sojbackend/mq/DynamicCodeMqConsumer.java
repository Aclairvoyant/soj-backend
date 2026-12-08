package com.sjdddd.sojbackend.mq;

import com.rabbitmq.client.Channel;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.judge.JudgeService;
import com.sjdddd.sojbackend.judge.JudgeLease;
import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.model.entity.QuestionSubmit;
import com.sjdddd.sojbackend.model.enums.QuestionSubmitStatusEnum;
import com.sjdddd.sojbackend.mq.config.DynamicMqConfigManager;
import com.sjdddd.sojbackend.service.ContestJudgeService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageListenerContainer;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import static com.sjdddd.sojbackend.constant.MqConstant.CODE_QUEUE;
import static com.sjdddd.sojbackend.constant.MqConstant.CONTEST_CODE_QUEUE;

/**
 * 线程安全的动态配置 MQ 消费者
 * 1. 所有 channel.basicAck / basicNack 严格在 AMQP 消费线程执行，彻底消除非线程安全 Channel 并发问题
 * 2. 通过 RabbitListenerEndpointRegistry 原生控制启停与并发度，消除 basicNack(requeue=true) CPU 热循环
 * 3. 复用受控虚拟线程执行器 + future.cancel(true) 实现超时中断，杜绝每消息新建 SingleThreadExecutor 泄漏
 */
@Component
@Slf4j
public class DynamicCodeMqConsumer {

    public static final String CODE_LISTENER_ID = "codeJudgeListener";
    public static final String CONTEST_LISTENER_ID = "contestJudgeListener";

    @Resource
    private JudgeService judgeService;

    @Resource
    private ContestJudgeService contestJudgeService;

    @Resource
    private DynamicMqConfigManager configManager;

    @Autowired(required = false)
    private RabbitListenerEndpointRegistry listenerEndpointRegistry;

    private ExecutorService judgeTimeoutExecutor;
    private final java.util.concurrent.ConcurrentHashMap<String, Future<?>> runningFutures = new java.util.concurrent.ConcurrentHashMap<>();
    public boolean cancelTask(String key) { var future=runningFutures.get(key);return future != null && future.cancel(true); }
    public void clearCancellation(String key) { /* Persisted submission status is the cancellation authority. */ }
    private volatile boolean ready;
    private volatile String appliedSettings;

    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void onApplicationReady() { configManager.initializeDefaultConfigs();ready=true;applyDynamicListenerSettings(); }

    private final AtomicInteger activeTaskCount = new AtomicInteger(0);

    @PostConstruct
    public void init() {
        judgeTimeoutExecutor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("动态 MQ 消费者初始化完成，最大并发数: {}", configManager.getMaxConcurrency());
        configManager.logCurrentConfig();
    }

    @PreDestroy
    public void destroy() {
        if (judgeTimeoutExecutor != null) {
            judgeTimeoutExecutor.shutdownNow();
        }
    }

    /**
     * 将数据库动态配置实时同步到 Spring AMQP 监听容器（支持运行期动态扩缩并发及启停）
     */
    @org.springframework.transaction.event.TransactionalEventListener(phase=org.springframework.transaction.event.TransactionPhase.AFTER_COMMIT, fallbackExecution=true)
    public void onConfigChanged(com.sjdddd.sojbackend.distributed.service.DistributedConfigChanged event) { configManager.onChange(event);applyDynamicListenerSettings(); }
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay=10000)
    public void refreshRuntimeSettings() {applyDynamicListenerSettings();}

    public void applyDynamicListenerSettings() {
        if (!ready || listenerEndpointRegistry == null) {
            return;
        }
        int concurrency = Math.max(1, configManager.getMaxConcurrency());
        boolean running = configManager.isQueueRunning();

        String settings=concurrency+":"+running;
        if(settings.equals(appliedSettings))return;
        updateContainer(CODE_LISTENER_ID, concurrency, running);
        updateContainer(CONTEST_LISTENER_ID, concurrency, running);
        appliedSettings=settings;
    }

    private void updateContainer(String listenerId, int concurrency, boolean shouldRun) {
        MessageListenerContainer container = listenerEndpointRegistry.getListenerContainer(listenerId);
        if (container instanceof SimpleMessageListenerContainer simple) {
            simple.setConcurrentConsumers(1);
            simple.setMaxConcurrentConsumers(concurrency);
            simple.setConcurrentConsumers(concurrency);
            simple.setPrefetchCount(1);
            if (shouldRun && !simple.isRunning()) {
                simple.start();
            } else if (!shouldRun && simple.isRunning()) {
                simple.stop();
            }
        }
    }

    @RabbitListener(id = CODE_LISTENER_ID, queues = {CODE_QUEUE}, ackMode = "MANUAL")
    public void receiveMessage(String message, Channel channel, @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        if (message == null || message.trim().isEmpty()) {
            log.error("判题消息为空，直接丢弃");
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        long questionSubmitId;
        try {
            questionSubmitId = Long.parseLong(message.trim());
        } catch (NumberFormatException e) {
            log.error("判题消息格式错误: {}", message);
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        // 若队列已暂停，先温和退避再重入队，避免热循环
        if (!configManager.isQueueRunning()) {
            sleepQuietly(1000L);
            channel.basicNack(deliveryTag, false, true);
            return;
        }

        activeTaskCount.incrementAndGet();
        try {
            boolean ok = awaitJudge(
                    () -> {
                        QuestionSubmit result = judgeService.doJudge(questionSubmitId);
                        if (result == null || !QuestionSubmitStatusEnum.SUCCESS.getValue().equals(result.getStatus())) {
                            throw new IllegalStateException("判题未返回成功状态: " + (result != null ? result.getStatus() : "null"));
                        }
                        return result;
                    },
                    "normal:" + questionSubmitId
            );
            if (ok) {
                channel.basicAck(deliveryTag, false);
            } else {
                channel.basicNack(deliveryTag, false, false);
            }
        } catch (JudgeLease.RetryDelivery busy) {
            sleepQuietly(1000L);
            channel.basicNack(deliveryTag, false, true);
        } finally {
            activeTaskCount.decrementAndGet();
        }
    }

    @RabbitListener(id = CONTEST_LISTENER_ID, queues = {CONTEST_CODE_QUEUE}, ackMode = "MANUAL")
    public void receiveContestMessage(String message, Channel channel, @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        if (message == null || message.trim().isEmpty()) {
            log.error("比赛判题消息为空，直接丢弃");
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        long contestSubmissionId;
        try {
            contestSubmissionId = Long.parseLong(message.trim());
        } catch (NumberFormatException e) {
            log.error("比赛判题消息格式错误: {}", message);
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        if (!configManager.isQueueRunning()) {
            sleepQuietly(1000L);
            channel.basicNack(deliveryTag, false, true);
            return;
        }

        activeTaskCount.incrementAndGet();
        try {
            boolean ok = awaitJudge(
                    () -> {
                        JudgeInfo judgeInfo = contestJudgeService.executeContestJudge(contestSubmissionId);
                        if (judgeInfo == null) {
                            throw new IllegalStateException("比赛判题返回空结果");
                        }
                        return judgeInfo;
                    },
                    "contest:" + contestSubmissionId
            );
            if (ok) {
                channel.basicAck(deliveryTag, false);
            } else {
                channel.basicNack(deliveryTag, false, false);
            }
        } catch (JudgeLease.RetryDelivery busy) {
            sleepQuietly(1000L);
            channel.basicNack(deliveryTag, false, true);
        } finally {
            activeTaskCount.decrementAndGet();
        }
    }

    private <T> boolean awaitJudge(Callable<T> task, String label) {
        // Keep the delivery: requeueing at each poll can exhaust the broker delivery limit.
        while (!Thread.currentThread().isInterrupted() && configManager.isQueueRunning()) {
            try {
                return executeWithRetry(task, label);
            } catch (JudgeLease.RetryDelivery busy) {
                sleepQuietly(1000L);
            }
        }
        throw new JudgeLease.RetryDelivery();
    }

    private <T> boolean executeWithRetry(Callable<T> task, String label) {
        int maxRetry = Math.max(0, configManager.getMaxRetry());
        int timeoutSeconds = Math.max(5, configManager.getTaskTimeout());

        for (int attempt = 0; attempt <= maxRetry; attempt++) {
            if (Thread.currentThread().isInterrupted()) return false;
            var finished = new java.util.concurrent.CountDownLatch(1);
            var future = new java.util.concurrent.FutureTask<T>(() -> {
                try { return ScopedValue.where(JudgeLease.TIMEOUT_SECONDS, timeoutSeconds).call(task::call); }
                finally { finished.countDown(); }
            });
            if (runningFutures.putIfAbsent(label, future) != null) throw new JudgeLease.RetryDelivery();
            judgeTimeoutExecutor.execute(future);
            try {
                future.get(timeoutSeconds, TimeUnit.SECONDS);
                log.info("{} 完成 (attempt={})", label, attempt);
                return true;
            } catch (TimeoutException te) {
                future.cancel(true);
                log.error("{} 超时 ({}s), attempt {}/{}", label, timeoutSeconds, attempt + 1, maxRetry + 1);
            } catch (Exception e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                if (cause instanceof JudgeLease.RetryDelivery busy) throw busy;
                if (cause instanceof com.sjdddd.sojbackend.judge.DuplicateJudgeException || cause instanceof java.util.concurrent.CancellationException) return true;
                if (cause instanceof InterruptedException) {Thread.currentThread().interrupt();return false;}
                if (cause instanceof BusinessException be && (be.getCode() < 50000 || be.getCode() == 50001)) {
                    // 非系统类业务异常不重试，直接进入死信队列
                    log.warn("{} 业务异常不重试: {}", label, be.getMessage());
                    return false;
                }
                log.error("{} 执行失败, attempt {}/{}: {}", label, attempt + 1, maxRetry + 1, cause.getMessage());
            } finally {
                runningFutures.remove(label, future);
            }
            try { if (!finished.await(5, TimeUnit.SECONDS)) return false; }
            catch (InterruptedException e) {Thread.currentThread().interrupt();return false;}

            if (attempt < maxRetry) {
                sleepQuietly(Math.min(1000L * (attempt + 1), 5000L));
            }
        }
        return false;
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    public int getActiveTaskCount() {
        return activeTaskCount.get();
    }

    public int getMaxConcurrency() {
        return configManager.getMaxConcurrency();
    }
}
