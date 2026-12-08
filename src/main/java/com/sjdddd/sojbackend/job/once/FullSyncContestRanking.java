package com.sjdddd.sojbackend.job.once;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.service.ContestRankingService;
import com.sjdddd.sojbackend.service.ContestService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 比赛排名全量同步任务
 */
@Component
@Slf4j
public class FullSyncContestRanking implements CommandLineRunner {

    @Resource
    private ContestService contestService;

    @Resource
    private ContestRankingService contestRankingService;

    @Value("${contest.ranking.sync-on-startup:false}")
    private boolean syncOnStartup;

    @Override
    public void run(String... args) throws Exception {
        if (!syncOnStartup) {
            log.info("启动时排名同步已禁用 (contest.ranking.sync-on-startup=false)");
            return;
        }

        log.info("开始全量同步比赛排名数据");

        try {
            // 查询所有需要同步的比赛
            QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
            queryWrapper.in("status", ContestConstant.STATUS_RUNNING, ContestConstant.STATUS_ENDED)
                    .eq("isDelete", 0);

            List<Contest> contests = contestService.list(queryWrapper);

            for (Contest contest : contests) {
                syncContestRanking(contest.getId());
            }

            log.info("全量同步比赛排名数据完成，共同步{}个比赛", contests.size());

        } catch (Exception e) {
            log.error("全量同步比赛排名数据失败", e);
        }
    }

    /**
     * 同步指定比赛的排名数据
     */
    private void syncContestRanking(Long contestId) {
        try {

            boolean success = contestRankingService.updateAllRankings(contestId);

            if (success) {
                long participantCount = contestRankingService.getParticipantCount(contestId);
                log.info("比赛排名同步完成: contestId={}, 参与者数量={}", contestId, participantCount);
            } else {
                log.warn("比赛排名同步可能未完全成功: contestId={}", contestId);
            }

        } catch (Exception e) {
            log.error("同步比赛排名失败: contestId={}", contestId, e);
        }
    }

    /**
     * 手动触发全量同步的方法
     */
    public void manualFullSync() {
        try {
            run();
        } catch (Exception e) {
            log.error("手动触发全量同步失败", e);
        }
    }
}
