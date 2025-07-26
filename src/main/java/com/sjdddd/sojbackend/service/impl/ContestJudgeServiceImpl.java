package com.sjdddd.sojbackend.service.impl;

import cn.hutool.json.JSONUtil;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBox;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBoxFactory;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBoxProxy;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;
import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.judge.strategy.ContestJudgeStrategy;
import com.sjdddd.sojbackend.judge.strategy.JudgeContext;
import com.sjdddd.sojbackend.model.dto.question.JudgeCase;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestSubmission;
import com.sjdddd.sojbackend.model.entity.Question;
import com.sjdddd.sojbackend.model.entity.QuestionSubmit;
import com.sjdddd.sojbackend.model.enums.JudgeInfoMessageEnum;
import com.sjdddd.sojbackend.mq.CodeMqProducer;
import com.sjdddd.sojbackend.service.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

import static com.sjdddd.sojbackend.constant.MqConstant.*;

/**
 * 比赛判题服务实现
 */
@Service
@Slf4j
public class ContestJudgeServiceImpl implements ContestJudgeService {

    @Value("${codesandbox.type:example}")
    private String sandboxType;

    @Resource
    private ContestSubmissionService contestSubmissionService;

    @Resource
    private ContestService contestService;

    @Resource
    private QuestionService questionService;

    @Resource
    private QuestionSubmitService questionSubmitService;

    @Resource
    private ContestRankingService contestRankingService;

    @Resource
    private CodeMqProducer codeMqProducer;

    @Override
    public JudgeInfo doContestJudge(Long contestSubmissionId) {
        // 获取比赛提交信息
        ContestSubmission contestSubmission = contestSubmissionService.getById(contestSubmissionId);
        if (contestSubmission == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "比赛提交不存在");
        }

        // 创建默认判题结果（异步判题）
        JudgeInfo judgeInfo = new JudgeInfo();
        judgeInfo.setMessage("判题中");
        judgeInfo.setTime(0L);
        judgeInfo.setMemory(0L);
        judgeInfo.setScore(0);

        // 先更新提交状态为"判题中"
        updateContestSubmissionResult(contestSubmission, judgeInfo);

        // 生产者发送消息到队列进行异步判题
        codeMqProducer.sendMessage(CONTEST_CODE_EXCHANGE_NAME, CONTEST_CODE_ROUTING_KEY, String.valueOf(contestSubmissionId));

        log.info("比赛判题消息已发送，提交ID: {}", contestSubmissionId);

        // 注意：真正判题结果会在MQ消费者中异步更新
        // 这里返回的只是初始状态
        return judgeInfo;
    }

    @Override
    public void updateContestRanking(ContestSubmission contestSubmission, JudgeInfo judgeInfo) {
        try {
            // 触发排名更新
            contestRankingService.updateUserRanking(
                    contestSubmission.getContestId(),
                    contestSubmission.getUserId(),
                    contestSubmission.getQuestionId(),
                    judgeInfo.getScore()
            );

            log.info("比赛排名更新成功，contestId: {}, userId: {}",
                    contestSubmission.getContestId(), contestSubmission.getUserId());
        } catch (Exception e) {
            log.error("比赛排名更新失败，contestId: {}, userId: {}, error: {}",
                    contestSubmission.getContestId(), contestSubmission.getUserId(), e.getMessage());
        }
    }

    /**
     * 更新比赛提交结果（公开方法，供MQ消费者调用）
     */
    public void updateContestSubmissionResult(ContestSubmission contestSubmission, JudgeInfo judgeInfo) {
        Integer status = determineSubmissionStatus(judgeInfo);
        String judgeInfoJson = formatJudgeInfo(judgeInfo);
        Integer score = judgeInfo.getScore() != null ? judgeInfo.getScore() : 0;

        boolean updated = contestSubmissionService.updateSubmissionStatus(
                contestSubmission.getId(), status, judgeInfoJson, score);

        if (!updated) {
            log.warn("更新比赛提交状态失败，submissionId: {}", contestSubmission.getId());
        }
    }

    /**
     * 根据判题结果确定提交状态
     */
    private Integer determineSubmissionStatus(JudgeInfo judgeInfo) {
        String message = judgeInfo.getMessage();
        if (JudgeInfoMessageEnum.ACCEPTED.getValue().equals(message)) {
            return 2; // 通过
        } else if (JudgeInfoMessageEnum.WRONG_ANSWER.getValue().equals(message) ||
                   JudgeInfoMessageEnum.TIME_LIMIT_EXCEEDED.getValue().equals(message) ||
                   JudgeInfoMessageEnum.MEMORY_LIMIT_EXCEEDED.getValue().equals(message) ||
                   JudgeInfoMessageEnum.RUNTIME_ERROR.getValue().equals(message) ||
                   JudgeInfoMessageEnum.COMPILE_ERROR.getValue().equals(message)) {
            return 3; // 失败
        } else {
            return 1; // 判题中
        }
    }

    /**
     * 格式化判题信息为JSON字符串
     */
    private String formatJudgeInfo(JudgeInfo judgeInfo) {
        return String.format("{\"message\":\"%s\",\"time\":%d,\"memory\":%d,\"score\":%d}",
                judgeInfo.getMessage(),
                judgeInfo.getTime() != null ? judgeInfo.getTime() : 0,
                judgeInfo.getMemory() != null ? judgeInfo.getMemory() : 0,
                judgeInfo.getScore() != null ? judgeInfo.getScore() : 0);
    }

    /**
     * 执行比赛判题（消息队列专用）
     * 直接对比赛提交进行判题，不创建临时QuestionSubmit
     */
    @Override
    public JudgeInfo executeContestJudge(Long contestSubmissionId) {
        try {
            // 1. 获取比赛提交信息
            ContestSubmission contestSubmission = contestSubmissionService.getById(contestSubmissionId);
            if (contestSubmission == null) {
                log.error("比赛提交不存在: {}", contestSubmissionId);
                return createErrorJudgeInfo("比赛提交不存在");
            }

            // 2. 获取比赛信息
            Contest contest = contestService.getById(contestSubmission.getContestId());
            if (contest == null) {
                log.error("比赛不存在: {}", contestSubmission.getContestId());
                return createErrorJudgeInfo("比赛不存在");
            }

            // 3. 获取题目信息
            Question question = questionService.getById(contestSubmission.getQuestionId());
            if (question == null) {
                log.error("题目不存在: {}", contestSubmission.getQuestionId());
                return createErrorJudgeInfo("题目不存在");
            }

            // 4. 执行代码沙箱判题
            ExecuteCodeResponse sandboxResponse = executeSandboxJudge(contestSubmission, question);
            if (sandboxResponse == null || sandboxResponse.getJudgeInfo() == null) {
                return createErrorJudgeInfo("沙箱判题失败");
            }

            // 5. 使用比赛判题策略进行结果处理
            JudgeInfo contestResult = executeContestJudgeStrategy(sandboxResponse, contest, question, contestSubmission);

            // 6. 更新比赛提交结果
            updateContestSubmissionResult(contestSubmission, contestResult);

            // 7. 更新比赛排名
            updateContestRanking(contestSubmission, contestResult);

            log.info("比赛判题执行完成，contestId: {}, userId: {}, questionId: {}, result: {}, score: {}",
                    contest.getId(), contestSubmission.getUserId(), contestSubmission.getQuestionId(),
                    contestResult.getMessage(), contestResult.getScore());

            return contestResult;

        } catch (Exception e) {
            log.error("执行比赛判题异常，submissionId: {}, error: {}", contestSubmissionId, e.getMessage(), e);
            return createErrorJudgeInfo("判题系统异常");
        }
    }

    /**
     * 执行沙箱判题
     * 返回沙箱执行响应，包含判题信息和输出结果
     */
    private ExecuteCodeResponse executeSandboxJudge(ContestSubmission contestSubmission, Question question) {
        try {
            // 初始化代码沙箱
            CodeSandBox codeSandBox = CodeSandBoxFactory.newInstance(sandboxType);
            codeSandBox = new CodeSandBoxProxy(codeSandBox);

            // 获取测试用例
            String judgeCaseStr = question.getJudgeCase();
            List<JudgeCase> judgeCaseList = JSONUtil.toList(judgeCaseStr, JudgeCase.class);
            List<String> inputList = judgeCaseList.stream()
                    .map(JudgeCase::getInput)
                    .collect(Collectors.toList());

            // 构建执行请求
            ExecuteCodeRequest executeCodeRequest = ExecuteCodeRequest.builder()
                    .code(contestSubmission.getCode())
                    .language(contestSubmission.getLanguage())
                    .inputList(inputList)
                    .build();

            // 执行代码并返回完整响应
            return codeSandBox.executeCode(executeCodeRequest);

        } catch (Exception e) {
            log.error("沙箱判题执行失败，submissionId: {}, error: {}", contestSubmission.getId(), e.getMessage(), e);
            return null;
        }
    }

    /**
     * 执行比赛判题策略
     */
    private JudgeInfo executeContestJudgeStrategy(ExecuteCodeResponse sandboxResponse, Contest contest,
                                                  Question question, ContestSubmission contestSubmission) {
        try {
            JudgeInfo sandboxResult = sandboxResponse.getJudgeInfo();

            // 创建临时QuestionSubmit对象（仅用于策略判题，不保存到数据库）
            QuestionSubmit tempQuestionSubmit = new QuestionSubmit();
            tempQuestionSubmit.setQuestionId(contestSubmission.getQuestionId());
            tempQuestionSubmit.setUserId(contestSubmission.getUserId());
            tempQuestionSubmit.setLanguage(contestSubmission.getLanguage());
            tempQuestionSubmit.setCode(contestSubmission.getCode());

            // 构建判题上下文
            JudgeContext judgeContext = new JudgeContext();
            judgeContext.setJudgeInfo(sandboxResult);
            judgeContext.setQuestion(question);
            judgeContext.setQuestionSubmit(tempQuestionSubmit);
            judgeContext.setContest(contest);
            judgeContext.setContestSubmission(contestSubmission);
            judgeContext.setContestJudge(true);

            // 获取测试用例和实际输出（用于策略判断）
            String judgeCaseStr = question.getJudgeCase();
            List<JudgeCase> judgeCaseList = JSONUtil.toList(judgeCaseStr, JudgeCase.class);
            judgeContext.setJudgeCaseList(judgeCaseList);

            List<String> inputList = judgeCaseList.stream()
                    .map(JudgeCase::getInput)
                    .collect(Collectors.toList());
            judgeContext.setInputList(inputList);

            // 设置程序的实际输出结果
            List<String> actualOutputList = sandboxResponse.getOutputList();
            judgeContext.setOutputList(actualOutputList);

            // 执行比赛判题策略
            ContestJudgeStrategy contestJudgeStrategy = new ContestJudgeStrategy();
            return contestJudgeStrategy.doJudge(judgeContext);

        } catch (Exception e) {
            log.error("比赛判题策略执行失败，submissionId: {}, error: {}", contestSubmission.getId(), e.getMessage(), e);
            return sandboxResponse.getJudgeInfo(); // 策略失败时返回原始结果
        }
    }

    /**
     * 创建错误判题结果
     */
    private JudgeInfo createErrorJudgeInfo(String errorMessage) {
        JudgeInfo judgeInfo = new JudgeInfo();
        judgeInfo.setMessage(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue());
        judgeInfo.setTime(0L);
        judgeInfo.setMemory(0L);
        judgeInfo.setScore(0);
        log.error("判题错误: {}", errorMessage);
        return judgeInfo;
    }
}
