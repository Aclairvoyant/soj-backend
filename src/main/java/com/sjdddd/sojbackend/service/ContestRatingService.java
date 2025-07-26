package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.sjdddd.sojbackend.model.entity.ContestRating;

import java.util.List;

/**
 * 比赛积分服务
 */
public interface ContestRatingService extends IService<ContestRating> {

    /**
     * 计算比赛积分
     */
    List<ContestRating> calculateRating(Long contestId);

    /**
     * 计算单个用户的积分变化
     */
    ContestRating calculateUserRating(Long contestId, Long userId, Integer rank, Integer performance);

    /**
     * 批量更新积分
     */
    boolean batchUpdateRating(List<ContestRating> ratings);

    /**
     * 获取用户参加比赛的积分记录
     */
    ContestRating getUserContestRating(Long contestId, Long userId);

    /**
     * 获取比赛的所有积分记录
     */
    List<ContestRating> getContestRatings(Long contestId);

    /**
     * 重新计算比赛积分
     */
    boolean recalculateRating(Long contestId);
}