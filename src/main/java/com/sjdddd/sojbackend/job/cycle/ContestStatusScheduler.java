package com.sjdddd.sojbackend.job.cycle;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestVirtualParticipation;
import com.sjdddd.sojbackend.service.ContestService;
import com.sjdddd.sojbackend.service.ContestVirtualParticipationService;
import com.sjdddd.sojbackend.service.WebSocketService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 比赛状态定时任务
 */
@Component
@Slf4j
public class ContestStatusScheduler {

    @Resource
    private ContestService contestService;

    @Resource
    private ContestVirtualParticipationService contestVirtualParticipationService;

    @Resource
    private WebSocketService webSocketService;

    @Resource private com.sjdddd.sojbackend.service.ContestRankingService rankingService;
    @Resource private com.sjdddd.sojbackend.service.ContestRatingService ratingService;
    @Resource private com.sjdddd.sojbackend.service.ContestSubmissionService submissionService;

    @Scheduled(cron = "15,45 * * * * *")
    public void settleEndedContests() {
        for (Contest c : contestService.list(new QueryWrapper<Contest>().eq("status",2).eq("ratingSettled",0).orderByAsc("endTime", "id"))) {
            try {
                if (Integer.valueOf(1).equals(c.getType()) && (Integer.valueOf(1).equals(c.getRevealStatus()) || Integer.valueOf(2).equals(c.getRevealStatus()))) return;
                if (submissionService.count(new QueryWrapper<com.sjdddd.sojbackend.model.entity.ContestSubmission>()
                    .eq("contestId",c.getId()).eq("isVirtual",0).in("status",0,1))>0) break;
                ratingService.recalculateRating(c.getId());
            } catch(Exception e) {log.error("比赛结算失败 contestId={}",c.getId(),e);}
            return; // The shared settlement service replays the complete affected timeline.
        }
    }

    /**
     * 每分钟检查比赛状态并更新
     */
    @Scheduled(cron = "0 * * * * *")
    public void updateContestStatus() {
        try {
            Date now = new Date();

            // 查询所有进行中的比赛
            QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", ContestConstant.STATUS_RUNNING)
                    .eq("isDelete", 0);

            List<Contest> contests = contestService.list(queryWrapper);

            for (Contest contest : contests) {
                if(Integer.valueOf(1).equals(contest.getType()) && (contest.getRevealStatus()==null || contest.getRevealStatus()==0)
                    && !now.before(com.sjdddd.sojbackend.contest.ContestStandings.freezeTime(contest))) {
                    contest.setRevealStatus(1);contestService.updateById(contest);
                }
                // 检查比赛是否应该结束
                if (now.after(contest.getEndTime())) {
                    contest.setStatus(ContestConstant.STATUS_ENDED);
                    if(Integer.valueOf(1).equals(contest.getType()) && (contest.getRevealStatus()==null || contest.getRevealStatus()==0))contest.setRevealStatus(1);
                    contest.setUpdateTime(now);

                    boolean updated = contestService.updateById(contest);
                    if (updated) {
                        log.info("比赛状态已更新为结束: contestId={}", contest.getId());

                        // 推送比赛结束通知
                        Map<String, Object> statusData = new HashMap<>();
                        statusData.put("contestId", contest.getId());
                        statusData.put("status", ContestConstant.STATUS_ENDED);
                        statusData.put("message", "比赛已结束");
                        webSocketService.pushContestStatusUpdate(contest.getId(), statusData);
                    }
                }
            }

        } catch (Exception e) {
            log.error("更新比赛状态失败", e);
        }
    }

    /**
     * 每分钟检查并启动等待中的比赛
     */
    @Scheduled(cron = "0 * * * * *")
    public void startWaitingContests() {
        try {
            Date now = new Date();

            // 查询等待开始的比赛
            QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", ContestConstant.STATUS_WAITING)
                    .le("startTime", now)
                    .eq("isDelete", 0);

            List<Contest> contests = contestService.list(queryWrapper);

            for (Contest contest : contests) {
                contest.setStatus(ContestConstant.STATUS_RUNNING);
                contest.setUpdateTime(now);

                boolean updated = contestService.updateById(contest);
                if (updated) {
                    log.info("比赛已开始: contestId={}", contest.getId());

                    // 推送比赛开始通知
                    Map<String, Object> statusData = new HashMap<>();
                    statusData.put("contestId", contest.getId());
                    statusData.put("status", ContestConstant.STATUS_RUNNING);
                    statusData.put("message", "比赛已开始");
                    webSocketService.pushContestStatusUpdate(contest.getId(), statusData);
                }
            }

        } catch (Exception e) {
            log.error("启动等待中的比赛失败", e);
        }
    }

    /**
     * 每分钟检查虚拟参赛超时情况
     */
    @Scheduled(cron = "0 * * * * *")
    public void checkVirtualParticipationTimeout() {
        try {
            Date now = new Date();

            // 查询所有进行中的虚拟参赛
            QueryWrapper<ContestVirtualParticipation> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", ContestConstant.VIRTUAL_STATUS_RUNNING)
                    .eq("isDelete", 0);

            List<ContestVirtualParticipation> virtualParticipations =
                    contestVirtualParticipationService.list(queryWrapper);

            for (ContestVirtualParticipation participation : virtualParticipations) {
                // 从比赛信息获取时长
                Contest contest = contestService.getById(participation.getContestId());
                if (contest == null || participation.getStartTime() == null) {
                    continue;
                }
                
                // 根据startTime + 比赛duration计算结束时间
                Date endTime = new Date(participation.getStartTime().getTime() + 
                        participation.getDuration() * 60000L);

                if (now.after(endTime)) {
                    contestVirtualParticipationService.endVirtualParticipation(participation.getContestId(),participation.getUserId());
                    participation.setStatus(ContestConstant.VIRTUAL_STATUS_ENDED);
                    participation.setUpdateTime(now);

                    boolean updated = contestVirtualParticipationService.updateById(participation);
                    if (updated) {
                        log.info("虚拟参赛已超时结束: participationId={}, userId={}",
                                participation.getId(), participation.getUserId());

                        // 推送虚拟参赛结束通知
                        Map<String, Object> statusData = new HashMap<>();
                        statusData.put("participationId", participation.getId());
                        statusData.put("status", ContestConstant.VIRTUAL_STATUS_ENDED);
                        statusData.put("message", "虚拟参赛时间已到");
                        webSocketService.sendToUser(participation.getContestId(),
                                participation.getUserId(), cn.hutool.json.JSONUtil.toJsonStr(statusData));
                    }
                }
            }

        } catch (Exception e) {
            log.error("检查虚拟参赛超时失败", e);
        }
    }

    /**
     * 每5分钟清理过期的比赛缓存
     */
    @Scheduled(cron = "0 */5 * * * *")
    public void cleanExpiredContestCache() {
        try {
            // 这里可以实现清理Redis中过期的比赛排名缓存
            log.debug("清理过期比赛缓存完成");
        } catch (Exception e) {
            log.error("清理过期比赛缓存失败", e);
        }
    }
}
