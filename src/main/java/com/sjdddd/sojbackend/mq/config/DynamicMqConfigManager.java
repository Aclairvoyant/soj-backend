package com.sjdddd.sojbackend.mq.config;

import com.sjdddd.sojbackend.distributed.service.DistributedBalanceConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

/**
 * 动态MQ配置管理器
 * 负责动态读取和应用数据库中的MQ队列配置
 * 
 * @author sjdddd
 */
@Component
@Slf4j
public class DynamicMqConfigManager {

    @Resource
    private DistributedBalanceConfigService distributedBalanceConfigService;

    // 配置键常量
    private static final String TASK_QUEUE_STATUS = "task_queue_status";
    private static final String TASK_QUEUE_MAX_CONCURRENCY = "task_queue_max_concurrency";
    private static final String TASK_QUEUE_TIMEOUT = "task_queue_timeout";
    private static final String TASK_QUEUE_MAX_RETRY = "task_queue_max_retry";
    
    // 默认配置值
    private static final String DEFAULT_STATUS = "RUNNING";
    private static final int DEFAULT_MAX_CONCURRENCY = 10;
    private static final int DEFAULT_TIMEOUT = 300; // 5分钟
    private static final int DEFAULT_MAX_RETRY = 3;

    /**
     * 获取队列状态
     * @return 队列状态：RUNNING, PAUSED, ERROR
     */
    private volatile java.util.Map<String,String> snapshot = java.util.Map.of();
    private volatile long loadedAt;
    @org.springframework.transaction.event.TransactionalEventListener(phase=org.springframework.transaction.event.TransactionPhase.AFTER_COMMIT, fallbackExecution=true)
    public void onChange(com.sjdddd.sojbackend.distributed.service.DistributedConfigChanged event) { loadedAt=0; }
    public synchronized void refresh() {
        if(System.nanoTime()-loadedAt < 1_000_000_000L && loadedAt!=0) return;
        snapshot=java.util.Map.copyOf(distributedBalanceConfigService.getConfigMapByType("task_queue"));loadedAt=System.nanoTime();
    }
    private String value(String key,String fallback) {refresh();return snapshot.getOrDefault(key,fallback);}
    public String getQueueStatus() {return value(TASK_QUEUE_STATUS,DEFAULT_STATUS);}
    public int getMaxConcurrency() {return Integer.parseInt(value(TASK_QUEUE_MAX_CONCURRENCY,"10"));}
    public int getTaskTimeout() {return Integer.parseInt(value(TASK_QUEUE_TIMEOUT,"300"));}
    public int getMaxRetry() {return Integer.parseInt(value(TASK_QUEUE_MAX_RETRY,"3"));}
    @org.springframework.transaction.annotation.Transactional(rollbackFor=Exception.class)
    public void resetDefaultConfigs() {
        distributedBalanceConfigService.saveOrUpdateConfig(TASK_QUEUE_STATUS,DEFAULT_STATUS,"task_queue","队列状态");
        distributedBalanceConfigService.saveOrUpdateConfig(TASK_QUEUE_MAX_CONCURRENCY,"10","task_queue","并发数");
        distributedBalanceConfigService.saveOrUpdateConfig(TASK_QUEUE_TIMEOUT,"300","task_queue","超时秒数");
        distributedBalanceConfigService.saveOrUpdateConfig(TASK_QUEUE_MAX_RETRY,"3","task_queue","重试次数");loadedAt=0;
    }

    /**
     * 检查队列是否处于运行状态
     * @return true-运行中，false-已暂停或错误
     */
    public boolean isQueueRunning() {
        return "RUNNING".equalsIgnoreCase(getQueueStatus());
    }

    /**
     * 初始化默认配置（如果不存在）
     */
    public void initializeDefaultConfigs() {
        try {
            // 初始化队列状态
            if (distributedBalanceConfigService.getConfigValue(TASK_QUEUE_STATUS) == null) {
                distributedBalanceConfigService.saveOrUpdateConfig(
                    TASK_QUEUE_STATUS, DEFAULT_STATUS, "task_queue", "任务队列状态");
            }

            // 初始化最大并发数
            if (distributedBalanceConfigService.getConfigValue(TASK_QUEUE_MAX_CONCURRENCY) == null) {
                distributedBalanceConfigService.saveOrUpdateConfig(
                    TASK_QUEUE_MAX_CONCURRENCY, String.valueOf(DEFAULT_MAX_CONCURRENCY), 
                    "task_queue", "任务队列最大并发数");
            }

            // 初始化超时时间
            if (distributedBalanceConfigService.getConfigValue(TASK_QUEUE_TIMEOUT) == null) {
                distributedBalanceConfigService.saveOrUpdateConfig(
                    TASK_QUEUE_TIMEOUT, String.valueOf(DEFAULT_TIMEOUT), 
                    "task_queue", "任务队列超时时间(秒)");
            }

            // 初始化最大重试次数
            if (distributedBalanceConfigService.getConfigValue(TASK_QUEUE_MAX_RETRY) == null) {
                distributedBalanceConfigService.saveOrUpdateConfig(
                    TASK_QUEUE_MAX_RETRY, String.valueOf(DEFAULT_MAX_RETRY), 
                    "task_queue", "任务队列最大重试次数");
            }

            log.info("MQ配置初始化完成");
        } catch (Exception e) {
            log.error("初始化MQ默认配置失败", e);
        }
    }

    /**
     * 打印当前配置（用于调试）
     */
    public void logCurrentConfig() {
        log.info("当前MQ配置 - 状态: {}, 并发数: {}, 超时: {}s, 重试: {}", 
                getQueueStatus(), getMaxConcurrency(), getTaskTimeout(), getMaxRetry());
    }
}