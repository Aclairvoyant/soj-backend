package com.sjdddd.sojbackend.service;

import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.model.entity.ContestSubmission;

/**
 * 比赛判题服务接口
 */
public interface ContestJudgeService {

    /**
     * 执行比赛判题
     * @param contestSubmissionId 比赛提交ID
     * @return 判题结果
     */
    JudgeInfo doContestJudge(Long contestSubmissionId);

    /**
     * 更新比赛排名
     * @param contestSubmission 比赛提交
     * @param judgeInfo 判题结果
     */
    void updateContestRanking(ContestSubmission contestSubmission, JudgeInfo judgeInfo);

    /**
     * 更新比赛提交结果
     * @param contestSubmission 比赛提交
     * @param judgeInfo 判题结果
     */
    void updateContestSubmissionResult(ContestSubmission contestSubmission, JudgeInfo judgeInfo);

    /**
     * 执行比赛判题（消息队列专用）
     * 直接对比赛提交进行判题，不创建临时QuestionSubmit
     * @param contestSubmissionId 比赛提交ID
     * @return 判题结果
     */
    JudgeInfo executeContestJudge(Long contestSubmissionId);
}