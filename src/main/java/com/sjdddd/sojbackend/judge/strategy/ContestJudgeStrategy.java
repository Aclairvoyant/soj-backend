package com.sjdddd.sojbackend.judge.strategy;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.model.dto.question.JudgeConfig;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestSubmission;
import com.sjdddd.sojbackend.model.entity.Question;
import com.sjdddd.sojbackend.model.enums.JudgeInfoMessageEnum;
import lombok.extern.slf4j.Slf4j;

import java.util.Date;

/**
 * 比赛判题策略
 * 处理比赛时间验证、ACM/OI/IOI 计分规则及封榜状态校验
 */
@Slf4j
public class ContestJudgeStrategy implements JudgeStrategy {

    @Override
    public JudgeInfo doJudge(JudgeContext judgeContext) {
        JudgeInfo judgeInfo = judgeContext.getJudgeInfo();
        Contest contest = judgeContext.getContest();
        ContestSubmission contestSubmission = judgeContext.getContestSubmission();
        Question question = judgeContext.getQuestion();

        if (judgeInfo == null || contest == null || contestSubmission == null || question == null) {
            log.error("比赛判题参数不完整");
            return buildErrorResult(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue(), 0L, 0L);
        }

        long rawTime = judgeInfo.getTime() != null ? judgeInfo.getTime() : 0L;
        long rawMemory = judgeInfo.getMemory() != null ? judgeInfo.getMemory() : 0L;

        if (!validateContestStatus(contest, contestSubmission)) {
            return buildErrorResult(JudgeInfoMessageEnum.DANGEROUS_OPERATION.getValue(), rawTime, rawMemory);
        }

        try {
            JudgeStrategy baseStrategy = getBaseJudgeStrategy(judgeContext);
            JudgeInfo baseResult = baseStrategy.doJudge(judgeContext);
            if (baseResult == null) {
                log.error("基础判题策略返回 null 结果");
                return buildErrorResult(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue(), rawTime, rawMemory);
            }

            JudgeInfo contestResult = applyContestScoringRules(baseResult, contest, question, contestSubmission, judgeContext);
            log.info("比赛判题完成，contestId: {}, userId: {}, questionId: {}, result: {}, score: {}",
                    contest.getId(), contestSubmission.getUserId(),
                    contestSubmission.getQuestionId(), contestResult.getMessage(), contestResult.getScore());
            return contestResult;
        } catch (Exception e) {
            log.error("比赛判题执行异常: {}", e.getMessage(), e);
            return buildErrorResult(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue(), rawTime, rawMemory);
        }
    }

    private JudgeInfo buildErrorResult(String message, long time, long memory) {
        JudgeInfo errorResult = new JudgeInfo();
        errorResult.setMessage(message);
        errorResult.setTime(time);
        errorResult.setMemory(memory);
        errorResult.setScore(0);
        return errorResult;
    }

    private boolean validateContestStatus(Contest contest, ContestSubmission contestSubmission) {
        Date submitTime = contestSubmission.getSubmitTime();
        if (submitTime == null) {
            return true;
        }
        if (contest.getStartTime() != null && submitTime.before(contest.getStartTime())) {
            log.warn("提交时间早于比赛开始时间，contestId: {}, submitTime: {}, startTime: {}",
                    contest.getId(), submitTime, contest.getStartTime());
            return false;
        }
        boolean isVirtual = contestSubmission.getIsVirtual() != null && contestSubmission.getIsVirtual() == 1;
        if (!isVirtual && contest.getEndTime() != null && submitTime.after(contest.getEndTime())) {
            log.warn("正式参赛提交时间晚于比赛结束时间，contestId: {}, submitTime: {}, endTime: {}",
                    contest.getId(), submitTime, contest.getEndTime());
            return false;
        }
        return true;
    }

    private JudgeStrategy getBaseJudgeStrategy(JudgeContext judgeContext) {
        String lang = judgeContext.getContestSubmission() != null
                ? judgeContext.getContestSubmission().getLanguage()
                : null;
        if ("java".equalsIgnoreCase(lang)) {
            return new JavaJudgeStrategy();
        }
        return new DefaultJudgeStrategy();
    }

    private JudgeInfo applyContestScoringRules(
            JudgeInfo baseResult,
            Contest contest,
            Question question,
            ContestSubmission contestSubmission,
            JudgeContext judgeContext
    ) {
        JudgeInfo contestResult = new JudgeInfo();
        contestResult.setMessage(baseResult.getMessage());
        contestResult.setMemory(baseResult.getMemory());
        contestResult.setTime(baseResult.getTime());

        Integer contestType = contest.getType();
        if (Integer.valueOf(ContestConstant.TYPE_ACM).equals(contestType)) {
            contestResult.setScore(applyACMScoring(baseResult));
        } else if (Integer.valueOf(ContestConstant.TYPE_OI).equals(contestType)) {
            contestResult.setScore(applyOIScoring(baseResult, question, judgeContext, false));
        } else if (Integer.valueOf(ContestConstant.TYPE_IOI).equals(contestType)) {
            contestResult.setScore(applyOIScoring(baseResult, question, judgeContext, true));
        } else {
            contestResult.setScore(baseResult.getScore() != null ? baseResult.getScore() : 0);
        }

        contestResult.setSubtaskScores(baseResult.getSubtaskScores());
        contestResult.setTestCaseResults(baseResult.getTestCaseResults());
        contestResult.setMessage(baseResult.getMessage());
        applyContestSpecialRules(contestResult, contest, contestSubmission);
        return contestResult;
    }

    private Integer applyACMScoring(JudgeInfo judgeInfo) {
        if (JudgeInfoMessageEnum.ACCEPTED.getValue().equals(judgeInfo.getMessage())) {
            return ContestConstant.FULL_SCORE;
        }
        return 0;
    }

    /**
     * OI / IOI 赛制计分：支持子任务计分、AC 满分以及非子任务按测试点比例给分
     */
    private Integer applyOIScoring(JudgeInfo judgeInfo, Question question, JudgeContext judgeContext, boolean isIoi) {
        String message = judgeInfo.getMessage();
        int fullScore = judgeContext.getContestFullScore() == null ? ContestConstant.FULL_SCORE : judgeContext.getContestFullScore();

        if (JudgeInfoMessageEnum.RUNTIME_ERROR.getValue().equals(message)
                || JudgeInfoMessageEnum.COMPILE_ERROR.getValue().equals(message)
                || JudgeInfoMessageEnum.SYSTEM_ERROR.getValue().equals(message)
                || JudgeInfoMessageEnum.DANGEROUS_OPERATION.getValue().equals(message)) {
            return 0;
        }

        // 若启用了子任务模式，走子任务依赖计分
        String judgeConfigStr = question.getJudgeConfig();
        if (StrUtil.isNotBlank(judgeConfigStr)) {
            try {
                JudgeConfig judgeConfig = JSONUtil.toBean(judgeConfigStr, JudgeConfig.class);
                if (judgeConfig != null && Boolean.TRUE.equals(judgeConfig.getEnableSubtasks())) {
                    SubtaskScoreCalculator calculator = new SubtaskScoreCalculator();
                    JudgeInfo subtaskResult = calculator.calculateSubtaskScores(
                            judgeInfo,
                            judgeConfig,
                            judgeContext.getJudgeCaseList(),
                            judgeContext.getInputList(),
                            judgeContext.getOutputList()
                    );
                    if (subtaskResult != null && subtaskResult.getScore() != null) {
                        judgeInfo.setSubtaskScores(subtaskResult.getSubtaskScores());
                        judgeInfo.setTestCaseResults(subtaskResult.getTestCaseResults());
                        judgeInfo.setMessage(subtaskResult.getMessage());
                        int configuredFull = judgeConfig.getTotalScore() == null ? judgeConfig.getSubtasks().stream()
                            .mapToInt(t -> t.getScore() == null ? 0 : t.getScore()).sum() : judgeConfig.getTotalScore();
                        return configuredFull > 0 ? Math.max(0, Math.min(fullScore,
                            (int)Math.round(subtaskResult.getScore() * (double)fullScore / configuredFull))) : 0;
                    }
                }
            } catch (Exception e) {
                log.warn("子任务计分解析异常，降级为按测试点计分: {}", e.getMessage());
            }
        }

        // AC 直接满分（修复此前 baseScore 为 null 导致 AC 得 0 分的缺陷）
        if (JudgeInfoMessageEnum.ACCEPTED.getValue().equals(message)) {
            return fullScore;
        }

        int baseScore = judgeInfo.getScore() != null ? judgeInfo.getScore() : 0;
        return (int)Math.round(Math.max(0, Math.min(100, baseScore)) * (double)fullScore / 100);
    }

    private void applyContestSpecialRules(JudgeInfo judgeInfo, Contest contest, ContestSubmission contestSubmission) {
        if (Integer.valueOf(ContestConstant.TYPE_ACM).equals(contest.getType())
                && !JudgeInfoMessageEnum.ACCEPTED.getValue().equals(judgeInfo.getMessage())) {
            log.debug("ACM 错误提交产生罚时，contestId: {}, userId: {}, penaltyTime: {}m",
                    contest.getId(), contestSubmission.getUserId(), contest.getPenaltyTime());
        }
        if (isFrozenPeriod(contest)) {
            log.debug("封榜期间提交，contestId: {}, userId: {}", contest.getId(), contestSubmission.getUserId());
        }
    }

    private boolean isFrozenPeriod(Contest contest) {
        if (contest == null || contest.getEndTime() == null) {
            return false;
        }
        Date now = new Date();
        Date endTime = contest.getEndTime();
        long frozenTimeMillis = endTime.getTime() - 60L * 60L * 1000L;
        Date frozenTime = new Date(frozenTimeMillis);
        return now.after(frozenTime) && now.before(endTime);
    }
}
