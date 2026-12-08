package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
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

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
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

    @Resource private com.sjdddd.sojbackend.mapper.UserRatingHistoryMapper historyMapper;
    @Resource private com.sjdddd.sojbackend.service.ContestSubmissionService submissionService;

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
        var previous = getUserContestRating(contestId,userId);
        Integer currentRating = previous == null ? getUserCurrentRating(userId) : previous.getOldRating();

        // 获取比赛参与人数（用于ELO计算）
        int totalParticipants = contestRankingService.getOfficialParticipantCount(contestId);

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
        if (ratings == null || ratings.isEmpty()) return true;
        for (Long id : ratings.stream().map(ContestRating::getContestId).distinct().toList()) recalculateRating(id);
        return true;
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
        // A common lock and chronological replay keep automatic and manual settlement identical.
        List<Contest> contests = baseMapper.selectTimelineContests();
        Contest target = contests.stream().filter(c -> contestId.equals(c.getId())).findFirst().orElse(null);
        com.sjdddd.sojbackend.exception.ThrowUtils.throwIf(target == null,
            com.sjdddd.sojbackend.common.ErrorCode.OPERATION_ERROR, "比赛尚未结束");
        final Date requestedEnd = target.getEndTime();
        for (Contest c : contests) {
            if(c.getEndTime().after(requestedEnd)) break;
            if(!Integer.valueOf(1).equals(c.getIsDelete()) && !Integer.valueOf(1).equals(c.getRatingSettled())) {
                target=c;
                break;
            }
        }
        final Long replayFrom=target.getId();
        var affectedIds=contests.subList(contests.indexOf(target),contests.size()).stream().map(Contest::getId).toList();
        com.sjdddd.sojbackend.exception.ThrowUtils.throwIf(submissionService.count(
            new QueryWrapper<com.sjdddd.sojbackend.model.entity.ContestSubmission>().in("contestId",affectedIds)
                .eq("isVirtual",0).in("status",0,1))>0, com.sjdddd.sojbackend.common.ErrorCode.OPERATION_ERROR,
            "请等待本次重算涉及的正式提交全部判题完成");
        com.sjdddd.sojbackend.exception.ThrowUtils.throwIf(contests.subList(contests.indexOf(target),contests.size()).stream()
            .anyMatch(c -> !Integer.valueOf(1).equals(c.getIsDelete()) && Integer.valueOf(1).equals(c.getType())
                && (Integer.valueOf(1).equals(c.getRevealStatus()) || Integer.valueOf(2).equals(c.getRevealStatus()))),
            com.sjdddd.sojbackend.common.ErrorCode.OPERATION_ERROR, "请先完成本次重算涉及比赛的滚榜");
        var stored = baseMapper.selectIncludingDeleted();
        var existing = stored.stream().collect(Collectors.toMap(r -> r.getContestId()+":"+r.getUserId(), r->r, (a,b)->a));
        Map<Long,Integer> current = new java.util.HashMap<>();
        Map<Long,Integer> maximum = new java.util.HashMap<>();
        Map<Long,Integer> counts = new java.util.HashMap<>();
        Map<Long,Date> last = new java.util.HashMap<>();
        Map<Long,Contest> contestMap = contests.stream().collect(Collectors.toMap(Contest::getId,c->c));
        // Preserve each user's actual pre-history baseline, including imported ratings.
        for (Contest c : contests) for (ContestRating rating : stored) if(c.getId().equals(rating.getContestId()))
            current.putIfAbsent(rating.getUserId(), rating.getOldRating());
        for (var user : userRatingService.list()) current.putIfAbsent(user.getUserId(),user.getCurrentRating());
        Map<Long,Date> baselineTime = new java.util.HashMap<>();
        for (Contest c : contests) for (ContestRating rating : stored) if(c.getId().equals(rating.getContestId()))
            baselineTime.putIfAbsent(rating.getUserId(),c.getEndTime());
        maximum.putAll(current);
        var adjustments = userRatingHistoryService.list(new QueryWrapper<com.sjdddd.sojbackend.model.entity.UserRatingHistory>()
            .isNull("contestId").orderByAsc("createTime", "id"));
        for(var adjustment:adjustments) if(!baselineTime.containsKey(adjustment.getUserId())) {
            current.put(adjustment.getUserId(),adjustment.getOldRating());
            baselineTime.put(adjustment.getUserId(),adjustment.getCreateTime());
        }
        maximum.putAll(current);
        int adjustmentIndex=0;
        boolean replay=false;
        for (Contest c : contests) {
            if(c.getId().equals(replayFrom)) replay=true;
            while(adjustmentIndex<adjustments.size() && !adjustments.get(adjustmentIndex).getCreateTime().after(c.getEndTime())) {
                var adjustment=adjustments.get(adjustmentIndex++);
                // Baseline of the first contest already contains preceding manual changes.
                if (!adjustment.getCreateTime().before(baselineTime.getOrDefault(adjustment.getUserId(),new Date(0)))) {
                    current.merge(adjustment.getUserId(),adjustment.getRatingChange(),Integer::sum);
                    maximum.merge(adjustment.getUserId(),current.get(adjustment.getUserId()),Math::max);
                }
            }
            if (Integer.valueOf(1).equals(c.getIsDelete())) {
                for (ContestRating rating : stored) if(c.getId().equals(rating.getContestId()) && !Integer.valueOf(1).equals(rating.getIsDelete())) {
                    // A deleted contest retains its published contribution to the rating ledger.
                    int before=current.getOrDefault(rating.getUserId(),rating.getOldRating());
                    int after=Math.max(0,before+rating.getRatingChange());
                    current.put(rating.getUserId(),after);maximum.merge(rating.getUserId(),after,Math::max);
                    counts.merge(rating.getUserId(),1,Integer::sum);last.put(rating.getUserId(),c.getEndTime());
                }
                continue;
            }
            if(replay) contestRankingService.updateAllRankings(c.getId());
            List<ContestRanking> rankings=contestRankingService.list(new QueryWrapper<ContestRanking>()
                .eq("contestId",c.getId()).eq("isVirtual",0).orderByAsc("`rank`"));
            for(ContestRanking rank:rankings) {
                String key=c.getId()+":"+rank.getUserId();
                ContestRating old=existing.get(key);
                ContestRating rating;
                if(!replay && old!=null && !Integer.valueOf(1).equals(old.getIsDelete())) rating=old;
                else if(!replay) continue;
                else {
                    int before=current.getOrDefault(rank.getUserId(),INITIAL_RATING);
                    int after=Math.max(0,before+calculateELORatingChange(before,rank.getRank(),rankings.size()));
                    rating=new ContestRating();rating.setIsDelete(0);rating.setContestId(c.getId());rating.setUserId(rank.getUserId());
                    rating.setOldRating(before);rating.setNewRating(after);rating.setRatingChange(after-before);
                    rating.setRank(rank.getRank());rating.setPerformance(rank.getTotalScore());
                    if(old==null) com.sjdddd.sojbackend.exception.ThrowUtils.throwIf(!save(rating),com.sjdddd.sojbackend.common.ErrorCode.OPERATION_ERROR,"保存积分失败");
                    else {rating.setId(old.getId());com.sjdddd.sojbackend.exception.ThrowUtils.throwIf(baseMapper.restore(rating)!=1,com.sjdddd.sojbackend.common.ErrorCode.OPERATION_ERROR,"更新积分失败");}
                    var history=historyMapper.selectIncludingDeleted(c.getId(),rank.getUserId());
                    if(history==null)history=new com.sjdddd.sojbackend.model.entity.UserRatingHistory();
                    history.setContestId(c.getId());history.setUserId(rank.getUserId());history.setOldRating(before);
                    history.setNewRating(after);history.setRatingChange(after-before);
                    history.setReason(ContestConstant.RATING_CHANGE_REASON_CONTEST+": "+c.getTitle()+" (排名: "+rank.getRank()+")");
                    boolean written = history.getId()==null ? userRatingHistoryService.save(history) : historyMapper.restore(history)==1;
                    com.sjdddd.sojbackend.exception.ThrowUtils.throwIf(!written,com.sjdddd.sojbackend.common.ErrorCode.OPERATION_ERROR,"保存积分历史失败");
                }
                current.put(rank.getUserId(),rating.getNewRating());maximum.merge(rank.getUserId(),rating.getNewRating(),Math::max);
                counts.merge(rank.getUserId(),1,Integer::sum);last.put(rank.getUserId(),c.getEndTime());
            }
            if(replay) com.sjdddd.sojbackend.exception.ThrowUtils.throwIf(!contestService.update(
                new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Contest>()
                    .eq("id",c.getId()).set("ratingSettled",1)),
                com.sjdddd.sojbackend.common.ErrorCode.OPERATION_ERROR, "保存比赛积分结算状态失败");
        }
        while(adjustmentIndex<adjustments.size()) {
            var adjustment=adjustments.get(adjustmentIndex++);
            if (!adjustment.getCreateTime().before(baselineTime.getOrDefault(adjustment.getUserId(),new Date(0)))) {
                current.merge(adjustment.getUserId(),adjustment.getRatingChange(),Integer::sum);
                maximum.merge(adjustment.getUserId(),current.get(adjustment.getUserId()),Math::max);
            }
        }
        for(Long userId:last.keySet()) {
            UserRating user=userRatingService.getUserRating(userId);
            if(user==null)user=userRatingService.initUserRating(userId);
            user.setCurrentRating(current.get(userId));user.setMaxRating(Math.max(maximum.get(userId),current.get(userId)));
            user.setContestCount(counts.get(userId));user.setLastContestTime(last.get(userId));
            com.sjdddd.sojbackend.exception.ThrowUtils.throwIf(!userRatingService.updateById(user),
                com.sjdddd.sojbackend.common.ErrorCode.OPERATION_ERROR, "保存用户积分失败");
        }
        return true;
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
        if(totalParticipants <= 0 || rank <= 0) return 0;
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
