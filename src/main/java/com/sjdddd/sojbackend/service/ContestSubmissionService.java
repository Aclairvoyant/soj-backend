package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.sjdddd.sojbackend.model.entity.ContestSubmission;

import java.util.List;

/**
 * 比赛提交服务
 */
public interface ContestSubmissionService extends IService<ContestSubmission> {

    /**
     * 提交代码到比赛
     */
    Long submitToContest(Long contestId, Long userId, Long questionId, String language, String code);

    /**
     * 获取用户在比赛中的提交记录
     */
    List<ContestSubmission> getUserSubmissions(Long contestId, Long userId);

    /**
     * 获取比赛的所有提交记录
     */
    List<ContestSubmission> getContestSubmissions(Long contestId);

    /**
     * 获取题目的提交记录
     */
    List<ContestSubmission> getQuestionSubmissions(Long contestId, Long questionId);

    /**
     * 更新提交状态
     */
    boolean updateSubmissionStatus(Long submissionId, Integer status, String judgeInfo, Integer score);

    /**
     * 获取用户最佳提交
     */
    ContestSubmission getUserBestSubmission(Long contestId, Long userId, Long questionId);

    /**
     * 获取比赛提交统计
     */
    int getSubmissionCount(Long contestId);

    /**
     * 获取用户提交统计
     */
    int getUserSubmissionCount(Long contestId, Long userId);

    /**
     * 分页获取用户在比赛中的提交记录
     */
    Page<ContestSubmission> getUserSubmissionsPage(Long contestId, Long userId, Long questionId, Long current, Long size);

    /**
     * 分页获取比赛所有提交记录（支持多条件筛选）
     */
    Page<ContestSubmission> getAllContestSubmissionsPage(Long contestId, Long questionId, Integer status, String language, Long current, Long size);
}