package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.sjdddd.sojbackend.model.entity.ContestRanking;
import com.sjdddd.sojbackend.model.vo.contest.ACMContestRankingVO;
import com.sjdddd.sojbackend.model.vo.contest.ContestRankingVO;
import com.sjdddd.sojbackend.model.vo.contest.IOIContestRankingVO;
import com.sjdddd.sojbackend.model.vo.contest.OIContestRankingVO;

import java.util.List;

/**
 * 比赛排名服务
 */
public interface ContestRankingService extends IService<ContestRanking> {

    /**
     * 计算用户排名
     */
    ContestRanking calculateUserRanking(Long contestId, Long userId);

    /**
     * 计算虚拟参赛排名
     */
    ContestRanking calculateVirtualRanking(Long contestId, Long userId);
    
    /**
     * 计算比赛排名
     */
    List<ContestRanking> calculateRanking(Long contestId);

    /**
     * 获取比赛排名列表
     */
    List<ContestRankingVO> getContestRanking(Long contestId, int page, int size);

    /**
     * 获取正式参赛排名
     */
    List<ContestRankingVO> getOfficialRanking(Long contestId, int page, int size);

    /**
     * 获取虚拟参赛排名
     */
    List<ContestRankingVO> getVirtualRanking(Long contestId, int page, int size);

    /**
     * 获取混合排名（正式+虚拟）
     */
    List<ContestRankingVO> getMixedRanking(Long contestId, int page, int size);

    /**
     * 获取用户排名
     */
    ContestRankingVO getUserRanking(Long contestId, Long userId);
    ContestRankingVO getUserRanking(Long contestId, Long userId, Integer category);

    /**
     * 获取用户排名位置
     */
    Integer getUserRankPosition(Long contestId, Long userId);

    /**
     * 批量更新排名
     */
    boolean batchUpdateRanking(List<ContestRanking> rankings);

    /**
     * 更新比赛所有用户排名
     */
    boolean updateAllRankings(Long contestId);

    /**
     * 更新用户排名
     */
    boolean updateUserRanking(Long contestId, Long userId, Long questionId, Integer score);

    /**
     * 删除比赛排名
     */
    boolean deleteContestRanking(Long contestId);

    /**
     * 获取比赛参赛人数
     */
    int getParticipantCount(Long contestId);

    /**
     * 获取比赛正式参赛人数
     */
    int getOfficialParticipantCount(Long contestId);

    /**
     * 获取比赛虚拟参赛人数
     */
    int getVirtualParticipantCount(Long contestId);

    /**
     * 检查比赛是否封榜
     */
    boolean isFrozen(Long contestId);

    /**
     * 获取封榜排名
     */
    List<ContestRankingVO> getFrozenRanking(Long contestId, int page, int size);

    /**
     * 获取ACM比赛排名（包含详细做题记录和尝试次数）
     */
    List<ACMContestRankingVO> getACMRanking(Long contestId, int page, int size);

    /**
     * 获取ACM正式参赛排名
     */
    List<ACMContestRankingVO> getACMOfficialRanking(Long contestId, int page, int size);

    /**
     * 获取ACM虚拟参赛排名
     */
    List<ACMContestRankingVO> getACMVirtualRanking(Long contestId, int page, int size);

    /**
     * 获取OI比赛排名（按总分排序，支持部分分）
     */
    List<OIContestRankingVO> getOIRanking(Long contestId, int page, int size);

    /**
     * 获取OI正式参赛排名
     */
    List<OIContestRankingVO> getOIOfficialRanking(Long contestId, int page, int size);

    /**
     * 获取OI虚拟参赛排名
     */
    List<OIContestRankingVO> getOIVirtualRanking(Long contestId, int page, int size);

    /**
     * 获取IOI比赛排名（支持子任务计分）
     */
    List<IOIContestRankingVO> getIOIRanking(Long contestId, int page, int size);

    /**
     * 获取IOI正式参赛排名
     */
    List<IOIContestRankingVO> getIOIOfficialRanking(Long contestId, int page, int size);

    /**
     * 获取IOI虚拟参赛排名
     */
    List<IOIContestRankingVO> getIOIVirtualRanking(Long contestId, int page, int size);
}