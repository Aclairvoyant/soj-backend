package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.mapper.ContestRatingMapper;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestRanking;
import com.sjdddd.sojbackend.model.entity.ContestRating;
import com.sjdddd.sojbackend.model.entity.UserRating;
import com.sjdddd.sojbackend.service.ContestRatingService;
import com.sjdddd.sojbackend.service.ContestRankingService;
import com.sjdddd.sojbackend.service.ContestService;
import com.sjdddd.sojbackend.service.UserRatingHistoryService;
import com.sjdddd.sojbackend.service.UserRatingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * 比赛积分服务实现
 */
@Service
@Slf4j
public class ContestRatingServiceImpl extends ServiceImpl<ContestRatingMapper, ContestRating>
        implements ContestRatingService {

    @Resource
    private ContestService contestService;

    @Resource
    private ContestRankingService contestRankingService;

    @Resource
    private UserRatingHistoryService userRatingHistoryService;

    @Resource
    private UserRatingService userRatingService;

    private static final int INITIAL_RATING = 1500;
    private static final double ELO_BASE = 10.0;
    private static final double ELO_DIVISOR = 400.0;

    @Override
    @Transactional
    public List<ContestRating> calculateRating(Long contestId) {
        // 获取比赛信息
        Contest contest = contestService.getById(contestId);
        if (contest == null) {
            return new ArrayList<>();
        }

        // 获取比赛排名
        List<ContestRanking> rankings = contestRankingService.list(
                new QueryWrapper<ContestRanking>()
                        .eq("contestId", contestId)
                        .eq("isVirtual", 0) // 只计算正式参赛
                        .orderByAsc("`rank`")
        );

        List<ContestRating> ratings = new ArrayList<>();

        for (ContestRanking ranking : rankings) {
            ContestRating rating = calculateUserRating(contestId, ranking.getUserId(),
                    ranking.getRank(), ranking.getTotalScore());
            if (rating != null) {
                ratings.add(rating);
            }
        }

        return ratings;
    }

    @Override
    public ContestRating calculateUserRating(Long contestId, Long userId, Integer rank, Integer performance) {
        // 获取用户当前积分（优先从user_rating表获取，确保数据一致性）
        Integer currentRating = getUserCurrentRating(userId);

        // 获取比赛参与人数（用于ELO计算）
        int totalParticipants = contestRankingService.getParticipantCount(contestId);

        // 使用ELO算法计算积分变化
        int ratingChange = calculateELORatingChange(currentRating, rank, totalParticipants);
        int newRating = currentRating + ratingChange;

        // 积分不能低于0
        newRating = Math.max(0, newRating);

        ContestRating rating = new ContestRating();
        rating.setContestId(contestId);
        rating.setUserId(userId);
        rating.setOldRating(currentRating);
        rating.setNewRating(newRating);
        rating.setRatingChange(ratingChange);
        rating.setRank(rank);
        rating.setPerformance(performance);
        rating.setCreateTime(new Date());
        rating.setUpdateTime(new Date());
        rating.setIsDelete(0);

        return rating;
    }

    @Override
    @Transactional
    public boolean batchUpdateRating(List<ContestRating> ratings) {
        if (ratings.isEmpty()) {
            return true;
        }

        try {
            // 1. 批量保存contest_rating记录
            boolean saveResult = this.saveBatch(ratings);
            if (!saveResult) {
                log.error("保存contest_rating记录失败");
                return false;
            }

            // 2. 更新user_rating表和user_rating_history表
            for (ContestRating rating : ratings) {
                Long userId = rating.getUserId();
                Integer newRating = rating.getNewRating();

                // 更新user_rating表（包括当前积分、最高积分、参赛次数）
                boolean updateUserRating = userRatingService.updateUserRating(userId, newRating, rating.getContestId());
                if (!updateUserRating) {
                    log.error("更新user_rating失败: userId={}, newRating={}, contestId={}", userId, newRating, rating.getContestId());
                    throw new RuntimeException("更新用户积分失败");
                }

                // 添加积分历史记录
                boolean addHistory = userRatingHistoryService.addRatingHistory(
                        userId,
                        rating.getContestId(),
                        rating.getOldRating(),
                        rating.getNewRating(),
                        ContestConstant.RATING_CHANGE_REASON_CONTEST + ": " + contestService.getById(rating.getContestId()).getTitle()
                        + " (排名: " + rating.getRank() + ")"
                );
                if (!addHistory) {
                    log.error("添加积分历史失败: userId={}, contestId={}", userId, rating.getContestId());
                    throw new RuntimeException("添加积分历史失败");
                }
            }

            log.info("批量更新积分成功，更新了{}条记录", ratings.size());
            return true;
        } catch (Exception e) {
            log.error("批量更新积分失败", e);
            throw e; // 让事务回滚
        }
    }

    @Override
    public ContestRating getUserContestRating(Long contestId, Long userId) {
        return this.getOne(new QueryWrapper<ContestRating>()
                .eq("contestId", contestId)
                .eq("userId", userId)
                .eq("isDelete", 0));
    }

    @Override
    public List<ContestRating> getContestRatings(Long contestId) {
        return this.list(new QueryWrapper<ContestRating>()
                .eq("contestId", contestId)
                .eq("isDelete", 0)
                .orderByAsc("`rank`"));
    }

    @Override
    @Transactional
    public boolean recalculateRating(Long contestId) {
        try {
            // 先删除该比赛的所有积分记录（包括逻辑删除的）
            baseMapper.delete(new QueryWrapper<ContestRating>()
                    .eq("contestId", contestId));

            // 重新计算积分
            List<ContestRating> ratings = calculateRating(contestId);

            // 检查是否有重复数据并去重
            ratings = deduplicateRatings(ratings);

            // 批量保存新的积分记录
            return batchUpdateRating(ratings);
        } catch (Exception e) {
            log.error("重新计算比赛积分失败: contestId={}", contestId, e);
            return false;
        }
    }

    /**
     * 获取用户当前积分（优先从user_rating表获取，确保数据一致性）
     */
    private Integer getUserCurrentRating(Long userId) {
        // 优先从user_rating表获取
        if (userRatingService.hasRatingRecord(userId)) {
            UserRating userRating = userRatingService.getUserRating(userId);
            if (userRating != null) {
                return userRating.getCurrentRating();
            }
        }

        // 如果user_rating表没有记录，尝试从历史记录获取
        Integer ratingFromHistory = userRatingHistoryService.getCurrentRating(userId);

        // 如果历史记录也没有，初始化用户积分记录
        if (ratingFromHistory.equals(INITIAL_RATING) && !userRatingService.hasRatingRecord(userId)) {
            userRatingService.initUserRating(userId);
        }

        return ratingFromHistory;
    }

    /**
     * 使用ELO算法计算积分变化
     * 基于期望表现vs实际表现来计算积分变化
     */
    private int calculateELORatingChange(int currentRating, int rank, int totalParticipants) {
        // 计算期望得分（基于当前积分vs平均积分1500）
        double expectedScore = 1.0 / (1.0 + Math.pow(ELO_BASE, (INITIAL_RATING - currentRating) / ELO_DIVISOR));

        // 计算实际得分（排名越好得分越高）
        double actualScore = Math.max(0.0, 1.0 - (double) (rank - 1) / totalParticipants);

        // 根据当前积分确定K因子（积分越高变化越小）
        int kFactor;
        if (currentRating >= 2400) {
            kFactor = 16; // 高手积分变化较小
        } else if (currentRating >= 2100) {
            kFactor = 24; // 中高手积分变化适中
        } else if (currentRating >= 1800) {
            kFactor = 32; // 普通选手标准变化
        } else {
            kFactor = 40; // 新手积分变化较大，便于快速定位水平
        }

        // 根据参与人数调整K因子（参与人数越多，积分变化应该越大）
        if (totalParticipants >= 100) {
            kFactor = (int) (kFactor * 1.2); // 大型比赛积分变化稍大
        } else if (totalParticipants <= 20) {
            kFactor = (int) (kFactor * 0.8); // 小型比赛积分变化稍小
        }

        // ELO公式：新积分 = 旧积分 + K * (实际得分 - 期望得分)
        int ratingChange = (int) Math.round(kFactor * (actualScore - expectedScore));

        log.debug("ELO积分计算: 当前积分={}, 排名={}/{}, 期望得分={}, 实际得分={}, K因子={}, 积分变化={}",
                currentRating, rank, totalParticipants, expectedScore, actualScore, kFactor, ratingChange);

        return ratingChange;
    }

    /**
     * 根据 contestId 和 userId 去重
     */
    private List<ContestRating> deduplicateRatings(List<ContestRating> ratings) {
        return ratings.stream()
                .filter(distinctByKey(rating -> rating.getContestId() + "_" + rating.getUserId()))
                .collect(Collectors.toList());
    }

    /**
     * 创建去重的 Predicate
     */
    private static <T> Predicate<T> distinctByKey(Function<? super T, ?> keyExtractor) {
        Set<Object> seen = ConcurrentHashMap.newKeySet();
        return t -> seen.add(keyExtractor.apply(t));
    }
}
