package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.sjdddd.sojbackend.model.entity.UserRating;
import com.sjdddd.sojbackend.model.vo.contest.UserRatingVO;

import java.util.List;
import java.util.Map;

/**
 * 用户积分服务
 */
public interface UserRatingService extends IService<UserRating> {

    /**
     * 获取用户积分
     */
    UserRating getUserRating(Long userId);

    /**
     * 获取用户积分VO
     */
    UserRatingVO getUserRatingVO(Long userId);

    /**
     * 初始化用户积分
     */
    UserRating initUserRating(Long userId);

    /**
     * 更新用户积分
     */
    boolean updateUserRating(Long userId, Integer newRating);

    /**
     * 更新用户积分（包含比赛ID，用于正确计算参赛次数）
     */
    boolean updateUserRating(Long userId, Integer newRating, Long contestId);

    /**
     * 计算比赛后的积分变化
     */
    Map<Long, Integer> calculateRatingChanges(Long contestId);

    /**
     * 批量更新用户积分
     */
    boolean batchUpdateRatings(Map<Long, Integer> ratingChanges, Long contestId);

    /**
     * 获取积分排行榜
     */
    List<UserRatingVO> getRatingLeaderboard(int page, int size);

    /**
     * 获取用户积分排名
     */
    Integer getUserRatingRank(Long userId);

    /**
     * 重新计算比赛积分
     */
    boolean recalculateRating(Long contestId);

    /**
     * 删除比赛积分记录
     */
    boolean deleteContestRating(Long contestId);

    /**
     * 获取积分统计信息
     */
    Map<String, Object> getRatingStats();

    /**
     * 检查用户是否有积分记录
     */
    boolean hasRatingRecord(Long userId);
}