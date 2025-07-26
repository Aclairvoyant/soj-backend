package com.sjdddd.sojbackend.service;

import com.sjdddd.sojbackend.model.entity.UserRatingHistory;
import com.sjdddd.sojbackend.model.vo.contest.UserRatingHistoryVO;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;
import java.util.Map;

/**
 * 用户积分历史服务
 */
public interface UserRatingHistoryService extends IService<UserRatingHistory> {

    /**
     * 获取用户积分历史
     */
    List<UserRatingHistoryVO> getUserRatingHistory(Long userId);

    /**
     * 获取比赛积分历史
     */
    List<UserRatingHistoryVO> getContestRatingHistory(Long contestId);

    /**
     * 获取用户最近的积分变化
     */
    List<UserRatingHistoryVO> getRecentRatingChanges(Long userId, Integer limit);

    /**
     * 获取用户积分统计
     */
    Map<String, Object> getUserRatingStats(Long userId);

    /**
     * 添加积分历史记录
     */
    boolean addRatingHistory(Long userId, Long contestId, Integer oldRating, Integer newRating, String reason);

    /**
     * 获取用户当前积分
     */
    Integer getCurrentRating(Long userId);

    /**
     * 获取用户积分变化趋势
     */
    List<UserRatingHistory> getRatingTrend(Long userId, Integer limit);
}