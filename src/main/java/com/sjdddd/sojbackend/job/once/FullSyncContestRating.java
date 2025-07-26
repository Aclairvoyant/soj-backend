package com.sjdddd.sojbackend.job.once;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.service.ContestRatingService;
import com.sjdddd.sojbackend.service.ContestService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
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

    @Override
    public void run(String... args) throws Exception {
        log.info("开始全量同步比赛积分数据");

        try {
            // 查询所有已结束的比赛
            QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", ContestConstant.STATUS_ENDED)
                    .eq("isDelete", 0);

            List<Contest> contests = contestService.list(queryWrapper);

            for (Contest contest : contests) {
                syncContestRating(contest.getId());
            }

            log.info("全量同步比赛积分数据完成，共同步{}个比赛", contests.size());

        } catch (Exception e) {
            log.error("全量同步比赛积分数据失败", e);
        }
    }

    /**
     * 同步指定比赛的积分数据
     */
    private void syncContestRating(Long contestId) {
        try {
            contestRatingService.recalculateRating(contestId);

            log.info("比赛积分同步完成: contestId={}", contestId);

        } catch (Exception e) {
            log.error("同步比赛积分失败: contestId={}", contestId, e);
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
