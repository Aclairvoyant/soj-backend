package com.sjdddd.sojbackend.job.cycle;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestRanking;
import com.sjdddd.sojbackend.service.ContestRankingService;
import com.sjdddd.sojbackend.service.ContestService;
import com.sjdddd.sojbackend.service.WebSocketService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 比赛排名定时任务
 */
@Component
@Slf4j
public class ContestRankingScheduler {

    @Resource
    private ContestService contestService;

    @Resource
    private ContestRankingService contestRankingService;

    @Resource
    private WebSocketService webSocketService;

    @Resource
    private RedisTemplate<String, Object> redisObjTemplate;

    @Resource
    private ObjectMapper objectMapper;

    /**
     * 每30秒更新实时排名
     */
    @Scheduled(cron = "0,30 * * * * *")
    public void updateRealTimeRanking() {
        try {
            // 查询所有进行中的比赛
            QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", ContestConstant.STATUS_RUNNING)
                    .eq("isDelete", 0);

            List<Contest> contests = contestService.list(queryWrapper);

            for (Contest contest : contests) {
                // 更新实时排名
                updateContestRanking(contest.getId());
            }

        } catch (Exception e) {
            log.error("更新实时排名失败", e);
        }
    }

    /**
     * 每5分钟同步排名数据到数据库
     */
    @Scheduled(cron = "0 */5 * * * *")
    public void syncRankingToDatabase() {
        try {
            // 查询所有进行中的比赛
            QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", ContestConstant.STATUS_RUNNING)
                    .eq("isDelete", 0);

            List<Contest> contests = contestService.list(queryWrapper);

            for (Contest contest : contests) {
                // 从Redis获取排名数据并同步到数据库
                syncContestRankingToDb(contest.getId());
            }

        } catch (Exception e) {
            log.error("同步排名数据到数据库失败", e);
        }
    }

    /**
     * 更新指定比赛的实时排名
     */
    private void updateContestRanking(Long contestId) {
        try {
            // 计算排名
            List<ContestRanking> ranks = contestRankingService.calculateRanking(contestId);

            // 缓存到Redis
            String rankingKey = "contest:rank:" + contestId;
            redisObjTemplate.opsForValue().set(rankingKey, ranks, 10, TimeUnit.MINUTES);

            // 推送排名更新
            webSocketService.pushRankingUpdate(contestId, ranks);

            log.debug("比赛排名已更新: contestId={}, 参与者数量={}", contestId, ranks.size());

        } catch (Exception e) {
            log.error("更新比赛排名失败: contestId={}", contestId, e);
        }
    }

    /**
     * 同步排名数据到数据库
     */
    private void syncContestRankingToDb(Long contestId) {
        try {
            String rankKey = "contest:rank:" + contestId;
            Object rankData = redisObjTemplate.opsForValue().get(rankKey);

            if (rankData != null) {
                // 使用ObjectMapper进行类型转换，避免ClassCastException
                List<ContestRanking> ranks = objectMapper.convertValue(
                    rankData,
                    new TypeReference<List<ContestRanking>>() {}
                );

                // 先更新，再处理新增
                for (ContestRanking rank : ranks) {
                    rank.setUpdateTime(new Date());

                    // 检查记录是否已存在
                    ContestRanking existingRank = contestRankingService.getOne(
                        new QueryWrapper<ContestRanking>()
                            .eq("contestId", rank.getContestId())
                            .eq("userId", rank.getUserId())
                            .eq("isVirtual", rank.getIsVirtual())
                            .eq("isDelete", 0)
                    );

                    if (existingRank != null) {
                        // 更新现有记录
                        existingRank.setRank(rank.getRank());
                        existingRank.setTotalScore(rank.getTotalScore());
                        existingRank.setTotalTime(rank.getTotalTime());
                        existingRank.setSolvedCount(rank.getSolvedCount());
                        existingRank.setLastSubmitTime(rank.getLastSubmitTime());
                        existingRank.setUpdateTime(new Date());
                        contestRankingService.updateById(existingRank);
                    } else {
                        // 创建新记录
                        rank.setCreateTime(new Date());
                        rank.setIsDelete(0);
                        contestRankingService.save(rank);
                    }
                }

                log.debug("排名数据已同步到数据库: contestId={}", contestId);
            }

        } catch (Exception e) {
            log.error("同步排名数据到数据库失败: contestId={}", contestId, e);
        }
    }

    /**
     * 每小时清理过期的排名缓存
     */
    @Scheduled(cron = "0 0 * * * *")
    public void cleanExpiredRankingCache() {
        try {
            // 查询已结束的比赛
            QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", ContestConstant.STATUS_ENDED)
                    .eq("isDelete", 0)
                    .lt("endTime", new Date(System.currentTimeMillis() - 24 * 60 * 60 * 1000)); // 24小时前结束的比赛

            List<Contest> contests = contestService.list(queryWrapper);

            for (Contest contest : contests) {
                String rankingKey = "contest:ranking:" + contest.getId();
                redisObjTemplate.delete(rankingKey);

                log.debug("已清理过期排名缓存: contestId={}", contest.getId());
            }

        } catch (Exception e) {
            log.error("清理过期排名缓存失败", e);
        }
    }
}
