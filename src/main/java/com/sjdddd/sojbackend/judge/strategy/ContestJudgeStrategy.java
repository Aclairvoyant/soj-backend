package com.sjdddd.sojbackend.judge.strategy;

import cn.hutool.json.JSONUtil;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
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
 * 处理比赛中的特殊判题逻辑，包括时间验证、计分规则、排名更新等
 */
@Slf4j
public class ContestJudgeStrategy implements JudgeStrategy {

    @Override
    public JudgeInfo doJudge(JudgeContext judgeContext) {
        JudgeInfo judgeInfo = judgeContext.getJudgeInfo();
        Contest contest = judgeContext.getContest();
        ContestSubmission contestSubmission = judgeContext.getContestSubmission();
        Question question = judgeContext.getQuestion();

        // 检查必要参数
        if (judgeInfo == null || contest == null || contestSubmission == null || question == null) {
            log.error("比赛判题参数不完整");
            JudgeInfo errorResult = new JudgeInfo();
            errorResult.setMessage(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue());
            errorResult.setTime(0L);
            errorResult.setMemory(0L);
            errorResult.setScore(0);
            return errorResult;
        }

        // 1. 验证比赛状态和时间
        if (!validateContestStatus(contest, contestSubmission)) {
            JudgeInfo errorResult = new JudgeInfo();
            errorResult.setMessage(JudgeInfoMessageEnum.DANGEROUS_OPERATION.getValue());
            errorResult.setTime(judgeInfo.getTime() != null ? judgeInfo.getTime() : 0L);
            errorResult.setMemory(judgeInfo.getMemory() != null ? judgeInfo.getMemory() : 0L);
            errorResult.setScore(0);
            return errorResult;
        }

        try {
            // 2. 获取基础判题策略并执行判题
            JudgeStrategy baseStrategy = getBaseJudgeStrategy(judgeContext);
            JudgeInfo baseResult = baseStrategy.doJudge(judgeContext);
            
            if (baseResult == null) {
                log.error("基础判题策略返回null结果");
                JudgeInfo errorResult = new JudgeInfo();
                errorResult.setMessage(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue());
                errorResult.setTime(judgeInfo.getTime() != null ? judgeInfo.getTime() : 0L);
                errorResult.setMemory(judgeInfo.getMemory() != null ? judgeInfo.getMemory() : 0L);
                errorResult.setScore(0);
                return errorResult;
            }

            // 3. 应用比赛特有的计分规则
            JudgeInfo contestResult = applyContestScoringRules(baseResult, contest, question, contestSubmission, judgeContext);

            log.info("比赛判题完成，contestId: {}, userId: {}, questionId: {}, result: {}, score: {}", 
                    contest.getId(), contestSubmission.getUserId(), 
                    contestSubmission.getQuestionId(), contestResult.getMessage(), contestResult.getScore());

            return contestResult;
            
        } catch (Exception e) {
            log.error("比赛判题执行异常: {}", e.getMessage(), e);
            JudgeInfo errorResult = new JudgeInfo();
            errorResult.setMessage(JudgeInfoMessageEnum.SYSTEM_ERROR.getValue());
            errorResult.setTime(judgeInfo.getTime() != null ? judgeInfo.getTime() : 0L);
            errorResult.setMemory(judgeInfo.getMemory() != null ? judgeInfo.getMemory() : 0L);
            errorResult.setScore(0);
            return errorResult;
        }
    }

    /**
     * 验证比赛状态和提交时间
     */
    private boolean validateContestStatus(Contest contest, ContestSubmission contestSubmission) {
        if (contest == null || contestSubmission == null) {
            return false;
        }

        Date now = new Date();
        Date submitTime = contestSubmission.getSubmitTime();

        // 检查比赛是否已开始
        if (submitTime.before(contest.getStartTime())) {
            log.warn("提交时间早于比赛开始时间，contestId: {}, submitTime: {}, startTime: {}", 
                    contest.getId(), submitTime, contest.getStartTime());
            return false;
        }

        // 对于非虚拟参赛，检查是否在比赛时间内
        if (contestSubmission.getIsVirtual() == 0) {
            if (submitTime.after(contest.getEndTime())) {
                log.warn("正式参赛提交时间晚于比赛结束时间，contestId: {}, submitTime: {}, endTime: {}", 
                        contest.getId(), submitTime, contest.getEndTime());
                return false;
            }
        } else {
            // 虚拟参赛的时间验证
            // 注意：虚拟参赛时间验证需要根据实际业务逻辑调整
            // 这里先允许虚拟参赛的所有提交通过时间验证
            log.debug("虚拟参赛提交通过时间验证，contestId: {}, userId: {}", 
                    contest.getId(), contestSubmission.getUserId());
        }

        return true;
    }

    /**
     * 获取基础判题策略
     */
    private JudgeStrategy getBaseJudgeStrategy(JudgeContext judgeContext) {
        // 对于比赛判题，直接使用默认策略
        return new DefaultJudgeStrategy();
    }

    /**
     * 应用比赛特有的计分规则
     */
    private JudgeInfo applyContestScoringRules(JudgeInfo baseResult, Contest contest, 
                                               Question question, ContestSubmission contestSubmission,
                                               JudgeContext judgeContext) {
        JudgeInfo contestResult = new JudgeInfo();
        contestResult.setMessage(baseResult.getMessage());
        contestResult.setMemory(baseResult.getMemory());
        contestResult.setTime(baseResult.getTime());

        // 获取比赛类型
        Integer contestType = contest.getType();
        
        if (contestType != null && contestType.equals(ContestConstant.TYPE_ACM)) {
            // ACM赛制：通过/不通过
            contestResult.setScore(applyACMScoring(baseResult, question));
        } else if (contestType != null && contestType.equals(ContestConstant.TYPE_OI)) {
            // OI赛制：按测试点给分，支持子任务
            contestResult.setScore(applyOIScoring(baseResult, question, judgeContext));
        } else if (contestType != null && contestType.equals(ContestConstant.TYPE_IOI)) {
            // IOI赛制：复杂子任务和部分分
            contestResult.setScore(applyIOIScoring(baseResult, question, judgeContext));
        } else {
            // 默认计分规则
            contestResult.setScore(baseResult.getScore());
        }

        // 应用比赛特殊规则
        applyContestSpecialRules(contestResult, contest, contestSubmission);

        return contestResult;
    }

    /**
     * ACM赛制计分：全部通过才得分
     */
    private Integer applyACMScoring(JudgeInfo judgeInfo, Question question) {
        String message = judgeInfo.getMessage();
        
        // 只有完全正确才得分
        if (JudgeInfoMessageEnum.ACCEPTED.getValue().equals(message)) {
            return ContestConstant.FULL_SCORE; // ACM通常是100分
        }
        
        return 0; // 不通过得0分
    }

    /**
     * OI赛制计分：支持子任务和测试点得分
     */
    private Integer applyOIScoring(JudgeInfo judgeInfo, Question question, JudgeContext judgeContext) {
        String message = judgeInfo.getMessage();
        Integer baseScore = judgeInfo.getScore();
        
        if (baseScore == null) {
            baseScore = 0;
        }

        // 如果是运行错误、编译错误等，直接返回0分
        if (JudgeInfoMessageEnum.RUNTIME_ERROR.getValue().equals(message) ||
            JudgeInfoMessageEnum.COMPILE_ERROR.getValue().equals(message) ||
            JudgeInfoMessageEnum.SYSTEM_ERROR.getValue().equals(message)) {
            return 0;
        }

        try {
            // 解析判题配置
            String judgeConfigStr = question.getJudgeConfig();
            JudgeConfig judgeConfig = JSONUtil.toBean(judgeConfigStr, JudgeConfig.class);
            
            // 如果启用了子任务模式，使用子任务计分
            if (judgeConfig != null && Boolean.TRUE.equals(judgeConfig.getEnableSubtasks())) {
                SubtaskScoreCalculator calculator = new SubtaskScoreCalculator();
                JudgeInfo subtaskResult = calculator.calculateSubtaskScores(
                    judgeInfo, judgeConfig, 
                    judgeContext.getJudgeCaseList(),
                    judgeContext.getInputList(),
                    judgeContext.getOutputList()
                );
                
                log.info("OI子任务计分完成，得分: {}", subtaskResult.getScore());
                return subtaskResult.getScore();
            }
            
        } catch (Exception e) {
            log.error("OI子任务计分异常，使用简单计分", e);
        }

        // 超时、内存超限给部分分
        if (JudgeInfoMessageEnum.TIME_LIMIT_EXCEEDED.getValue().equals(message) ||
            JudgeInfoMessageEnum.MEMORY_LIMIT_EXCEEDED.getValue().equals(message)) {
            return Math.max(0, (int)(baseScore * 0.5)); // 给50%的分数
        }

        // 返回基础得分
        return baseScore;
    }

    /**
     * IOI赛制计分：支持复杂的子任务和部分分
     */
    private Integer applyIOIScoring(JudgeInfo judgeInfo, Question question, JudgeContext judgeContext) {
        // IOI赛制通常比OI更复杂，支持更多的部分分策略
        return applyOIScoring(judgeInfo, question, judgeContext);
    }

    /**
     * 应用比赛特殊规则
     */
    private void applyContestSpecialRules(JudgeInfo judgeInfo, Contest contest, ContestSubmission contestSubmission) {
        // 罚时处理（ACM赛制）
        if (contest.getType() != null && contest.getType().equals(ContestConstant.TYPE_ACM)) {
            applyPenaltyTime(judgeInfo, contest, contestSubmission);
        }

        // 封榜期间的特殊处理
        if (isFrozenPeriod(contest)) {
            // 封榜期间可以选择隐藏部分判题结果
            log.info("封榜期间提交，contestId: {}, userId: {}", 
                    contest.getId(), contestSubmission.getUserId());
        }
    }

    /**
     * 应用罚时规则
     */
    private void applyPenaltyTime(JudgeInfo judgeInfo, Contest contest, ContestSubmission contestSubmission) {
        String message = judgeInfo.getMessage();
        
        // 只有错误提交才有罚时
        if (!JudgeInfoMessageEnum.ACCEPTED.getValue().equals(message)) {
            // 罚时信息可以在后续排名计算中使用
            log.debug("错误提交产生罚时，contestId: {}, userId: {}, penaltyTime: {} minutes", 
                    contest.getId(), contestSubmission.getUserId(), contest.getPenaltyTime());
        }
    }

    /**
     * 检查是否在封榜期间
     */
    private boolean isFrozenPeriod(Contest contest) {
        Date now = new Date();
        Date endTime = contest.getEndTime();
        
        // 比赛结束前1小时为封榜期间
        long frozenTimeMillis = endTime.getTime() - 60 * 60 * 1000;
        Date frozenTime = new Date(frozenTimeMillis);
        
        return now.after(frozenTime) && now.before(endTime);
    }
}