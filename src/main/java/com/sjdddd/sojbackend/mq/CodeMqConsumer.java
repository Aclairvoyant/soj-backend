package com.sjdddd.sojbackend.mq;

import com.rabbitmq.client.Channel;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.judge.JudgeService;
import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.model.entity.QuestionSubmit;
import com.sjdddd.sojbackend.model.enums.QuestionSubmitStatusEnum;
import com.sjdddd.sojbackend.service.ContestJudgeService;
import com.sjdddd.sojbackend.service.QuestionSubmitService;

import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

import java.io.IOException;

import static com.sjdddd.sojbackend.constant.MqConstant.CODE_QUEUE;
import static com.sjdddd.sojbackend.constant.MqConstant.CONTEST_CODE_QUEUE;

/**
 * Mq 消费者
 *
 * @author Shier
 * CreateTime 2023/6/24 15:53
 */
@Component
@Slf4j
public class CodeMqConsumer {

    @Resource
    private JudgeService judgeService;

    @Resource
    private QuestionSubmitService questionSubmitService;

    @Resource
    private ContestJudgeService contestJudgeService;


    /**
     * 指定程序监听的消息队列和确认机制
     *
     * @param message
     * @param channel
     * @param deliveryTag
     */
    @SneakyThrows
    @RabbitListener(queues = {CODE_QUEUE}, ackMode = "MANUAL", concurrency = "2")
    private void receiveMessage(String message, Channel channel, @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        System.out.println("接收到消息 ： " + message);
        long questionSubmitId = Long.parseLong(message);

//        if (message == null) {
//            // 消息为空，则拒绝消息（不重试），进入死信队列
//            channel.basicNack(deliveryTag, false, false);
//            throw new BusinessException(ErrorCode.NULL_ERROR, "消息为空");
//        }
        try {
            judgeService.doJudge(questionSubmitId);
            QuestionSubmit questionSubmit = questionSubmitService.getById(questionSubmitId);
            if (questionSubmit != null && !QuestionSubmitStatusEnum.SUCCESS.getValue().equals(questionSubmit.getStatus())) {
                channel.basicNack(deliveryTag, false, false);
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "判题失败");
            }
            System.out.println("新提交的信息：" + questionSubmit);
//            // 设置通过数
//            Long questionId = questionSubmit.getQuestionId();
//            log.info("题目:" + questionId);
//            Question question = questionService.getById(questionId);
//            Integer acceptedNum = question.getAcceptedNum();
//            Question updateQuestion = new Question();
//            synchronized (question.getAcceptedNum()) {
//                acceptedNum = acceptedNum + 1;
//                updateQuestion.setId(questionId);
//                updateQuestion.setAcceptedNum(acceptedNum);
//                boolean save = questionService.updateById(updateQuestion);
//                if (!save) {
//                    throw new BusinessException(ErrorCode.OPERATION_ERROR, "保存数据失败");
//                }
//            }
            // 手动确认消息
            channel.basicAck(deliveryTag, false);
        } catch (IOException e) {
            // 消息为空，则拒绝消息，进入死信队列
            channel.basicNack(deliveryTag, false, false);
            throw new RuntimeException(e);
        }
    }

    /**
     * 比赛判题消息队列处理
     */
    @SneakyThrows
    @RabbitListener(queues = {CONTEST_CODE_QUEUE}, ackMode = "MANUAL", concurrency = "2")
    private void receiveContestMessage(String message, Channel channel, @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        log.info("接收到比赛判题消息: {}", message);
        long contestSubmissionId = Long.parseLong(message);

        try {
            // 执行比赛判题
            JudgeInfo judgeInfo = contestJudgeService.executeContestJudge(contestSubmissionId);
            
            if (judgeInfo == null) {
                log.error("比赛判题失败，提交ID: {}", contestSubmissionId);
                channel.basicNack(deliveryTag, false, false);
                return;
            }

            log.info("比赛判题完成，提交ID: {}, 结果: {}, 得分: {}", 
                     contestSubmissionId, judgeInfo.getMessage(), judgeInfo.getScore());

            // 手动确认消息
            channel.basicAck(deliveryTag, false);

        } catch (Exception e) {
            log.error("比赛判题消息处理失败，提交ID: {}, 错误: {}", contestSubmissionId, e.getMessage(), e);
            // 拒绝消息，进入死信队列
            channel.basicNack(deliveryTag, false, false);
            throw new RuntimeException(e);
        }
    }

}
