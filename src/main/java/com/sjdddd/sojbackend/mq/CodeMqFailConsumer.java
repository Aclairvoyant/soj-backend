package com.sjdddd.sojbackend.mq;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.rabbitmq.client.Channel;
import com.sjdddd.sojbackend.judge.JudgeTaskLifecycle;
import com.sjdddd.sojbackend.model.entity.ContestSubmission;
import com.sjdddd.sojbackend.model.entity.QuestionSubmit;
import com.sjdddd.sojbackend.service.ContestSubmissionService;
import com.sjdddd.sojbackend.service.QuestionSubmitService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import java.io.IOException;
import static com.sjdddd.sojbackend.constant.MqConstant.*;

@Component
@Slf4j
public class CodeMqFailConsumer {
    @Resource private QuestionSubmitService questionSubmitService;
    @Resource private ContestSubmissionService contestSubmissionService;
    @Resource private JudgeTaskLifecycle taskLifecycle;
    @Resource private TransactionTemplate transactionTemplate;
    private static final String SYSTEM_INFO = "{\"message\":\"System Error\",\"time\":0,\"memory\":0}";

    @RabbitListener(queues = CODE_DLX_QUEUE, ackMode = "MANUAL")
    public void receiveMessage(String message, Channel channel, @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        consume(message, channel, tag, false);
    }

    @RabbitListener(queues = CONTEST_CODE_DLX_QUEUE, ackMode = "MANUAL")
    public void receiveContestMessage(String message, Channel channel, @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        consume(message, channel, tag, true);
    }

    private void consume(String message, Channel channel, long tag, boolean contest) throws IOException {
        long id;
        try {
            id = Long.parseLong(message == null ? "" : message.trim());
            if (id <= 0) throw new NumberFormatException();
        } catch (NumberFormatException invalid) {
            channel.basicNack(tag, false, false);
            return;
        }
        // Hold the delivery during a storage outage, without consuming broker delivery attempts.
        long delay = 250;
        for (;;) {
            boolean exists;
            try {
                exists = Boolean.TRUE.equals(transactionTemplate.execute(tx -> persistFailure(id, contest)));
            } catch (RuntimeException storageFailure) {
                if (!channel.isOpen()) throw new IOException("死信消费连接已关闭", storageFailure);
                log.warn("死信终态未提交，将重试: id={}, contest={}", id, contest, storageFailure);
                try {
                    Thread.sleep(delay);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    channel.basicNack(tag, false, true);
                    return;
                }
                delay = Math.min(5000, delay * 2);
                continue;
            }
            if (exists) channel.basicAck(tag, false);
            else channel.basicNack(tag, false, false);
            return;
        }
    }

    private boolean persistFailure(long id, boolean contest) {
        Integer status;
        String info;
        if (contest) {
            var submission = contestSubmissionService.getById(id);
            if (submission == null) return false;
            status = submission.getStatus();
            info = submission.getJudgeInfo();
        } else {
            var submission = questionSubmitService.getById(id);
            if (submission == null) return false;
            status = submission.getStatus();
            info = submission.getJudgeInfo();
        }
        if (Integer.valueOf(0).equals(status) || Integer.valueOf(1).equals(status)) {
            // A delayed dead letter may race a newly claimed attempt: never terminate its live lease.
            String unlocked = "(status = 0 OR (status = 1 AND (judgeLeaseUntil IS NULL OR judgeLeaseUntil <= CURRENT_TIMESTAMP(3))))";
            boolean updated = contest
                    ? contestSubmissionService.update(new LambdaUpdateWrapper<ContestSubmission>()
                            .eq(ContestSubmission::getId, id).apply(unlocked)
                            .set(ContestSubmission::getStatus, 3).set(ContestSubmission::getJudgeInfo, SYSTEM_INFO)
                            .set(ContestSubmission::getScore, 0).setSql("judgeLeaseOwner=NULL,judgeLeaseUntil=NULL"))
                    : questionSubmitService.update(new LambdaUpdateWrapper<QuestionSubmit>()
                            .eq(QuestionSubmit::getId, id).apply(unlocked)
                            .set(QuestionSubmit::getStatus, 3).set(QuestionSubmit::getJudgeInfo, SYSTEM_INFO)
                            .setSql("judgeLeaseOwner=NULL,judgeLeaseUntil=NULL"));
            if (!updated) throw new IllegalStateException("任务已变更或仍有执行者");
        } else if (!Integer.valueOf(3).equals(status)
                || (contest && !(JSONUtil.isTypeJSONObject(info) && "System Error".equals(JSONUtil.parseObj(info).getStr("message"))))) {
            return true;
        }
        // Also completes a pre-upgrade partial write on redelivery. Other terminal verdicts stay intact.
        taskLifecycle.failQueued(id, contest ? "比赛判题重试耗尽" : "普通判题重试耗尽");
        return true;
    }
}
