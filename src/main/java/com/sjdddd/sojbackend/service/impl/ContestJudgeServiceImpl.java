package com.sjdddd.sojbackend.service.impl;

import cn.hutool.json.JSONUtil;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBox;
import com.sjdddd.sojbackend.judge.JudgeCases;
import com.sjdddd.sojbackend.judge.JudgeLease;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBoxFactory;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBoxProxy;
import com.sjdddd.sojbackend.judge.codesandbox.DistributedCodeSandBox;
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
import com.sjdddd.sojbackend.service.ContestJudgeService;
import com.sjdddd.sojbackend.service.ContestRankingService;
import com.sjdddd.sojbackend.service.ContestService;
import com.sjdddd.sojbackend.service.ContestSubmissionService;
import com.sjdddd.sojbackend.service.QuestionService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.stream.Collectors;

import static com.sjdddd.sojbackend.constant.MqConstant.CONTEST_CODE_EXCHANGE_NAME;
import static com.sjdddd.sojbackend.constant.MqConstant.CONTEST_CODE_ROUTING_KEY;

/**
 * 比赛判题服务实现
 */
@Service
@Slf4j
public class ContestJudgeServiceImpl implements ContestJudgeService {

    private static final int STATUS_JUDGING = 1;
    private static final int STATUS_ACCEPTED = 2;
    private static final int STATUS_FAILED = 3;

    @Value("${codesandbox.type:example}")
    private String sandboxType;

    @Value("${distributed.judge.enabled:false}")
    private boolean distributedJudgeEnabled;

    @Resource
    private ContestSubmissionService contestSubmissionService;

    @Resource
    private ContestService contestService;

    @Resource
    private QuestionService questionService;

    @Resource
    private ContestRankingService contestRankingService;

    @Resource
    private CodeMqProducer codeMqProducer;

    @Resource
    private ObjectMapper objectMapper;

    @Resource
    private com.sjdddd.sojbackend.judge.JudgeTaskLifecycle taskLifecycle;

    @Resource private com.sjdddd.sojbackend.service.ContestQuestionService contestQuestionService;
    @Resource private com.sjdddd.sojbackend.service.ContestVirtualParticipationService virtualService;

    private final ContestJudgeStrategy contestJudgeStrategy = new ContestJudgeStrategy();

    @Override
    public JudgeInfo doContestJudge(Long contestSubmissionId) {
        ContestSubmission contestSubmission = contestSubmissionService.getById(contestSubmissionId);
        if (contestSubmission == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "比赛提交不存在");
        }

        JudgeInfo pendingInfo = new JudgeInfo();
        pendingInfo.setMessage(JudgeInfoMessageEnum.PENDING.getValue());
        pendingInfo.setTime(0L);
        pendingInfo.setMemory(0L);
        pendingInfo.setScore(0);

        contestSubmissionService.updateSubmissionStatus(contestSubmissionId, 0, formatJudgeInfo(pendingInfo), 0);
        taskLifecycle.enqueue(contestSubmissionId, contestSubmission.getLanguage(), true);
        codeMqProducer.sendMessage(CONTEST_CODE_EXCHANGE_NAME, CONTEST_CODE_ROUTING_KEY, String.valueOf(contestSubmissionId));
        log.info("比赛判题消息已发送，提交ID: {}", contestSubmissionId);
        return pendingInfo;
    }

    @Override
    public void updateContestRanking(ContestSubmission contestSubmission, JudgeInfo judgeInfo) {
        try {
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

    public void updateContestSubmissionResult(ContestSubmission contestSubmission, JudgeInfo judgeInfo) {
        Integer status = determineSubmissionStatus(judgeInfo);
        String judgeInfoJson = formatJudgeInfo(judgeInfo);
        Integer score = judgeInfo != null && judgeInfo.getScore() != null ? judgeInfo.getScore() : 0;

        boolean updated = contestSubmissionService.updateSubmissionStatus(
                contestSubmission.getId(), status, judgeInfoJson, score);
        if (!updated) {
            log.warn("更新比赛提交状态失败，submissionId: {}", contestSubmission.getId());
        }
    }

    /**
     * 映射判题结果至比赛提交状态：仅 Pending / 判题中为 1，AC 为 2，其余所有终态错误均为 3（防止卡死在“判题中”）
     */
    Integer determineSubmissionStatus(JudgeInfo judgeInfo) {
        if (judgeInfo == null || judgeInfo.getMessage() == null) {
            return STATUS_FAILED;
        }
        String message = judgeInfo.getMessage();
        if (JudgeInfoMessageEnum.ACCEPTED.getValue().equals(message)) {
            return STATUS_ACCEPTED;
        }
        if (JudgeInfoMessageEnum.PENDING.getValue().equals(message) || "判题中".equals(message)) {
            return STATUS_JUDGING;
        }
        return STATUS_FAILED;
    }

    private String formatJudgeInfo(JudgeInfo judgeInfo) {
        try {
            return objectMapper.writeValueAsString(judgeInfo);
        } catch (Exception e) {
            return JSONUtil.toJsonStr(judgeInfo);
        }
    }

    @Override
    public JudgeInfo executeContestJudge(Long contestSubmissionId) {
        ContestSubmission contestSubmission = contestSubmissionService.getById(contestSubmissionId);
        if (contestSubmission == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "比赛提交不存在: " + contestSubmissionId);
        }

        JudgeLease lease = JudgeLease.newAttempt();
        if (!contestSubmissionService.update(lease.claim(new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ContestSubmission>()
                .eq(ContestSubmission::getId, contestSubmissionId)))) {
            var current = contestSubmissionService.getById(contestSubmissionId);
            throw JudgeLease.missedClaim(current == null ? null : current.getStatus());
        }
        try {
        Contest contest = contestService.getById(contestSubmission.getContestId());
        if (contest == null) {
            JudgeInfo err = createErrorJudgeInfo("比赛不存在");

            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "比赛不存在: " + contestSubmission.getContestId());
        }

        var contestQuestion = contestQuestionService.getByContestId(contest.getId()).stream()
            .filter(q -> contestSubmission.getQuestionId().equals(q.getQuestionId())).findFirst().orElse(null);
        if (contestQuestion == null) throw new BusinessException(ErrorCode.PARAMS_ERROR, "题目不属于该比赛");
        if (Integer.valueOf(1).equals(contestSubmission.getIsVirtual())) {
            var participation = virtualService.getById(contestSubmission.getVirtualParticipationId());
            if (participation == null || !contestSubmission.getUserId().equals(participation.getUserId())
                || !contest.getId().equals(participation.getContestId()) || contestSubmission.getSubmitTime().before(participation.getStartTime())
                || participation.getEndTime() == null || !contestSubmission.getSubmitTime().before(participation.getEndTime()))
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "虚拟提交时间无效");
        } else if (contestSubmission.getSubmitTime().before(contest.getStartTime()) || !contestSubmission.getSubmitTime().before(contest.getEndTime())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "提交时间不在比赛期间");
        }
        Question question = questionService.getById(contestSubmission.getQuestionId());
        if (question == null) {
            JudgeInfo err = createErrorJudgeInfo("题目不存在");

            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "题目不存在: " + contestSubmission.getQuestionId());
        }

        // 一次性解析测试用例（消除重复 JSON 解析）
        List<JudgeCase> judgeCaseList = JudgeCases.parse(question.getJudgeCase(), ErrorCode.SYSTEM_ERROR);
        List<String> inputList = judgeCaseList.stream()
                .map(JudgeCase::getInput)
                .collect(Collectors.toList());

        ExecuteCodeResponse sandboxResponse = executeSandboxJudge(contestSubmission, inputList, question);
        if (sandboxResponse == null || sandboxResponse.getJudgeInfo() == null || sandboxResponse.isSystemError()) {
            JudgeInfo err = createErrorJudgeInfo("沙箱判题失败");

            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "比赛沙箱判题无有效响应: " + contestSubmissionId);
        }

        JudgeInfo contestResult = executeContestJudgeStrategy(
                sandboxResponse, contest, question, contestSubmission, judgeCaseList, inputList);

        if (contestResult == null || JudgeInfoMessageEnum.SYSTEM_ERROR.getValue().equals(contestResult.getMessage()))
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "比赛判题系统错误");
        if (Thread.currentThread().isInterrupted()) throw new BusinessException(ErrorCode.SYSTEM_ERROR, "判题已中断");
        boolean committed = contestSubmissionService.update(lease.finish(new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ContestSubmission>()
                .eq(ContestSubmission::getId,contestSubmissionId))
                .set(ContestSubmission::getStatus,determineSubmissionStatus(contestResult))
                .set(ContestSubmission::getJudgeInfo,formatJudgeInfo(contestResult))
                .set(ContestSubmission::getScore,contestResult.getScore() == null ? 0 : contestResult.getScore()));
        if (!committed) throw new com.sjdddd.sojbackend.judge.DuplicateJudgeException();
        updateContestRanking(contestSubmission, contestResult);
        if (!Integer.valueOf(1).equals(contestSubmission.getIsVirtual()))
            contestService.update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Contest>()
                .eq("id",contest.getId()).set("ratingSettled",0));

        log.info("比赛判题执行完成，contestId: {}, userId: {}, questionId: {}, result: {}, score: {}",
                contest.getId(), contestSubmission.getUserId(), contestSubmission.getQuestionId(),
                contestResult.getMessage(), contestResult.getScore());

        if (JudgeInfoMessageEnum.SYSTEM_ERROR.getValue().equals(contestResult.getMessage())) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "比赛判题系统错误: " + contestSubmissionId);
        }
        return contestResult;
        } catch (Exception e) {
            contestSubmissionService.update(lease.finish(new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ContestSubmission>()
                    .eq(ContestSubmission::getId,contestSubmissionId))
                    .set(ContestSubmission::getStatus,0));
            if (e instanceof com.sjdddd.sojbackend.judge.DuplicateJudgeException duplicate) throw duplicate;
            if (e instanceof BusinessException business) throw business;
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,"比赛判题异常: " + e.getMessage());
        }
    }

    private ExecuteCodeResponse executeSandboxJudge(ContestSubmission contestSubmission, List<String> inputList, Question question) {
        String sandboxTypeToUse = distributedJudgeEnabled ? ("distributed-pure".equals(sandboxType) ? sandboxType : "distributed") : sandboxType;
        CodeSandBox codeSandBox = new CodeSandBoxProxy(CodeSandBoxFactory.newInstance(sandboxTypeToUse));

        log.info("使用 {} 判题模式执行比赛提交ID: {}", distributedJudgeEnabled ? "分布式" : "传统", contestSubmission.getId());

        com.sjdddd.sojbackend.model.dto.question.JudgeConfig judgeConfig = parseJudgeConfig(question.getJudgeConfig());
        ExecuteCodeRequest executeCodeRequest = ExecuteCodeRequest.builder()
                .code(contestSubmission.getCode())
                .language(contestSubmission.getLanguage())
                .timeLimit(judgeConfig != null ? judgeConfig.getTimeLimit() : null)
                .memoryLimit(judgeConfig != null ? judgeConfig.getMemoryLimit() : null)
                .inputList(inputList)
                .build();

        if (distributedJudgeEnabled && codeSandBox instanceof DistributedCodeSandBox distributedCodeSandBox) {
            return distributedCodeSandBox.executeCode(executeCodeRequest, contestSubmission.getId(), true);
        }
        return codeSandBox.executeCode(executeCodeRequest);
    }

    private JudgeInfo executeContestJudgeStrategy(
            ExecuteCodeResponse sandboxResponse,
            Contest contest,
            Question question,
            ContestSubmission contestSubmission,
            List<JudgeCase> judgeCaseList,
            List<String> inputList
    ) {
        QuestionSubmit tempQuestionSubmit = new QuestionSubmit();
        tempQuestionSubmit.setQuestionId(contestSubmission.getQuestionId());
        tempQuestionSubmit.setUserId(contestSubmission.getUserId());
        tempQuestionSubmit.setLanguage(contestSubmission.getLanguage());
        tempQuestionSubmit.setCode(contestSubmission.getCode());

        JudgeContext judgeContext = new JudgeContext();
        judgeContext.setJudgeInfo(sandboxResponse.getJudgeInfo());
        judgeContext.setContestFullScore(contestQuestionService.getByContestId(contest.getId()).stream()
            .filter(q -> question.getId().equals(q.getQuestionId())).map(q -> q.getScore() == null ? 100 : q.getScore()).findFirst().orElse(100));
        judgeContext.setQuestion(question);
        judgeContext.setQuestionSubmit(tempQuestionSubmit);
        judgeContext.setContest(contest);
        judgeContext.setContestSubmission(contestSubmission);
        judgeContext.setContestJudge(true);
        judgeContext.setJudgeCaseList(judgeCaseList);
        judgeContext.setInputList(inputList);
        judgeContext.setOutputList(sandboxResponse.getOutputList());

        return contestJudgeStrategy.doJudge(judgeContext);
    }

    private com.sjdddd.sojbackend.model.dto.question.JudgeConfig parseJudgeConfig(String judgeConfigStr) {
        if (judgeConfigStr == null || judgeConfigStr.isBlank()) {
            return null;
        }
        try {
            return JSONUtil.toBean(judgeConfigStr, com.sjdddd.sojbackend.model.dto.question.JudgeConfig.class);
        } catch (Exception e) {
            log.warn("解析比赛题目 judgeConfig 失败，回退默认沙箱限制: {}", e.getMessage());
            return null;
        }
    }

    private JudgeInfo parseExistingJudgeInfo(String judgeInfoJson, Integer score) {
        if (judgeInfoJson != null && !judgeInfoJson.isBlank()) {
            try {
                return objectMapper.readValue(judgeInfoJson, JudgeInfo.class);
            } catch (Exception ignored) {
                // fallback below
            }
        }
        JudgeInfo fallback = new JudgeInfo();
        fallback.setScore(score != null ? score : 0);
        return fallback;
    }

    private JudgeInfo createErrorJudgeInfo(String errorMessage) {
        JudgeInfo judgeInfo = new JudgeInfo();
        judgeInfo.setMessage(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue());
        judgeInfo.setTime(0L);
        judgeInfo.setMemory(0L);
        judgeInfo.setScore(0);
        log.error("比赛判题错误: {}", errorMessage);
        return judgeInfo;
    }
}
