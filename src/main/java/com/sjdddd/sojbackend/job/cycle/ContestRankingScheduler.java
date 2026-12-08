package com.sjdddd.sojbackend.job.cycle;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestRanking;
import com.sjdddd.sojbackend.service.ContestRankingService;
import com.sjdddd.sojbackend.service.ContestService;
import com.sjdddd.sojbackend.service.WebSocketService;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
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
            contestRankingService.updateAllRankings(contestId);
            var visible = contestRankingService.getContestRanking(contestId, 1, Integer.MAX_VALUE);
            redisObjTemplate.opsForValue().set("contest:rank:" + contestId, visible, 1, TimeUnit.MINUTES);
            webSocketService.pushRankingUpdate(contestId, visible);
        } catch (Exception e) { log.error("更新比赛排名失败: contestId={}", contestId, e); }
    }
    private void syncContestRankingToDb(Long contestId) { contestRankingService.updateAllRankings(contestId); }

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
                String rankingKey = "contest:rank:" + contest.getId();
                redisObjTemplate.delete(rankingKey);

                log.debug("已清理过期排名缓存: contestId={}", contest.getId());
            }

        } catch (Exception e) {
            log.error("清理过期排名缓存失败", e);
        }
    }
}
