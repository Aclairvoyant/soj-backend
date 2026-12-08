package com.sjdddd.sojbackend.job.once;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.service.ContestRatingService;
import com.sjdddd.sojbackend.service.ContestService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 比赛积分全量同步任务
 */
@Component
@Slf4j
public class FullSyncContestRating implements CommandLineRunner {

    @Resource
    private ContestService contestService;

    @Resource
    private ContestRatingService contestRatingService;

    @org.springframework.beans.factory.annotation.Value("${contest.rating.sync-on-startup:false}")
    private boolean syncOnStartup;

    @Override
    public void run(String... args) throws Exception {
        if (!syncOnStartup) return;
        manualFullSync();
    }

    public void manualFullSync() {
        log.info("开始全量同步比赛积分数据");

        try {
            // 查询所有已结束的比赛
            QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", ContestConstant.STATUS_ENDED)
                    .eq("isDelete", 0).orderByAsc("endTime", "id");

            List<Contest> contests = contestService.list(queryWrapper);

            if (!contests.isEmpty()) syncContestRating(contests.get(0).getId());

            log.info("全量同步比赛积分数据完成，共同步{}个比赛", contests.size());

        } catch (Exception e) {
            log.error("全量同步比赛积分数据失败", e);
        }
    }

    /**
     * 同步指定比赛的积分数据
     */
    private void syncContestRating(Long contestId) {
        com.sjdddd.sojbackend.exception.ThrowUtils.throwIf(!contestRatingService.recalculateRating(contestId),
            com.sjdddd.sojbackend.common.ErrorCode.OPERATION_ERROR, "同步比赛积分失败");
        log.info("比赛积分同步完成: contestId={}", contestId);
    }

}
