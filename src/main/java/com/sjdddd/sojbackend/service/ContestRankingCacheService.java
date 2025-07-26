package com.sjdddd.sojbackend.service;

import com.sjdddd.sojbackend.model.entity.ContestRanking;
import com.sjdddd.sojbackend.model.vo.contest.ContestRankingVO;

import java.util.List;

/**
 * 比赛排名缓存服务
 */
public interface ContestRankingCacheService {

    /**
     * 获取比赛排名（从缓存）
     */
    List<ContestRankingVO> getRanking(Long contestId, int page, int size);

    /**
     * 获取虚拟参赛排名（从缓存）
     */
    List<ContestRankingVO> getVirtualRanking(Long contestId, int page, int size);

    /**
     * 更新用户排名到缓存
     */
    void updateUserRanking(Long contestId, Long userId, ContestRanking ranking);

    /**
     * 更新虚拟参赛排名到缓存
     */
    void updateVirtualRanking(Long contestId, Long userId, ContestRanking ranking);

    /**
     * 删除比赛排名缓存
     */
    void deleteRankingCache(Long contestId);

    /**
     * 删除虚拟参赛排名缓存
     */
    void deleteVirtualRankingCache(Long contestId);

    /**
     * 刷新比赛排名缓存
     */
    void refreshRankingCache(Long contestId);

    /**
     * 刷新虚拟参赛排名缓存
     */
    void refreshVirtualRankingCache(Long contestId);

    /**
     * 获取封榜排名（从缓存）
     */
    List<ContestRankingVO> getFrozenRanking(Long contestId, int page, int size);

    /**
     * 设置封榜排名缓存
     */
    void setFrozenRanking(Long contestId, List<ContestRankingVO> ranking);

    /**
     * 删除封榜排名缓存
     */
    void deleteFrozenRankingCache(Long contestId);

    /**
     * 计算排名分数（用于Redis ZSet排序）
     */
    double calculateRankingScore(ContestRanking ranking, Integer contestType);
}