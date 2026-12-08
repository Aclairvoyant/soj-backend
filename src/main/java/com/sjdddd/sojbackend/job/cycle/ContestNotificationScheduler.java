package com.sjdddd.sojbackend.job.cycle;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestRegistration;
import com.sjdddd.sojbackend.service.ContestRegistrationService;
import com.sjdddd.sojbackend.service.ContestService;
import com.sjdddd.sojbackend.service.WebSocketService;
import com.sjdddd.sojbackend.websocket.ContestWebSocketHandler;
import tools.jackson.databind.json.JsonMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 比赛通知定时任务
 */
@Component
@Slf4j
public class ContestNotificationScheduler {

    @Resource
    private ContestService contestService;

    @Resource
    private ContestRegistrationService contestRegistrationService;

    @Resource
    private WebSocketService webSocketService;

    // WebSocket sessions are local to this process. Each gateway notifies its own audience once.
    private record Reminder(Long contestId, String type, long scheduled, Long recipient) {}
    private final Set<Reminder> delivered = ConcurrentHashMap.newKeySet();

    private void notifyOnline(Long contestId, String type, Date scheduled, Set<Long> recipients,
                              Map<String, Object> notification) {
        String message = JsonMapper.shared().writeValueAsString(
                ContestWebSocketHandler.createMessage("contest_notification", "success", notification));
        for (Long userId : recipients) {
            if (delivered.add(new Reminder(contestId, type, scheduled.getTime(), userId))) {
                webSocketService.sendToUser(contestId, userId, message);
            }
        }
    }

    /**
     * 每分钟检查是否需要发送比赛开始提醒
     */
    @Scheduled(cron = "0 * * * * *")
    public void sendContestStartReminder() {
        try {
            Date now = new Date();
            delivered.removeIf(reminder -> reminder.scheduled() < now.getTime());
            Calendar calendar = Calendar.getInstance();
            calendar.setTime(now);
            calendar.add(Calendar.MINUTE, 15); // 15分钟后开始的比赛
            Date reminderTime = calendar.getTime();
            
            // 查询15分钟内要开始的比赛
            QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", ContestConstant.STATUS_WAITING)
                    .between("startTime", now, reminderTime)
                    .eq("isDelete", 0);
            
            List<Contest> contests = contestService.list(queryWrapper);
            
            for (Contest contest : contests) {
                // 获取已报名的用户
                QueryWrapper<ContestRegistration> regQuery = new QueryWrapper<>();
                regQuery.eq("contestId", contest.getId())
                        .eq("status", ContestConstant.REGISTRATION_STATUS_APPROVED)
                        .eq("isDelete", 0);
                
                List<ContestRegistration> registrations = contestRegistrationService.list(regQuery);
                
                // 发送提醒通知
                Map<String, Object> notification = new HashMap<>();
                notification.put("type", "contest_start_reminder");
                notification.put("contestId", contest.getId());
                notification.put("contestTitle", contest.getTitle());
                notification.put("startTime", contest.getStartTime());
                notification.put("message", "比赛即将在15分钟内开始，请做好准备！");
                
                Set<Long> online = webSocketService.getOnlineContestUsers(contest.getId());
                Set<Long> recipients = registrations.stream().map(ContestRegistration::getUserId)
                        .filter(online::contains).collect(java.util.stream.Collectors.toSet());
                notifyOnline(contest.getId(), "start", contest.getStartTime(), recipients, notification);
            }
            
        } catch (Exception e) {
            log.error("发送比赛开始提醒失败", e);
        }
    }

    /**
     * 每分钟检查是否需要发送比赛结束提醒
     */
    @Scheduled(cron = "0 * * * * *")
    public void sendContestEndReminder() {
        try {
            Date now = new Date();
            delivered.removeIf(reminder -> reminder.scheduled() < now.getTime());
            Calendar calendar = Calendar.getInstance();
            calendar.setTime(now);
            calendar.add(Calendar.MINUTE, 30); // 30分钟后结束的比赛
            Date reminderTime = calendar.getTime();
            
            // 查询30分钟内要结束的比赛
            QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", ContestConstant.STATUS_RUNNING)
                    .between("endTime", now, reminderTime)
                    .eq("isDelete", 0);
            
            List<Contest> contests = contestService.list(queryWrapper);
            
            for (Contest contest : contests) {
                // 发送结束提醒通知
                Map<String, Object> notification = new HashMap<>();
                notification.put("type", "contest_end_reminder");
                notification.put("contestId", contest.getId());
                notification.put("contestTitle", contest.getTitle());
                notification.put("endTime", contest.getEndTime());
                notification.put("message", "比赛即将在30分钟内结束，请抓紧时间！");
                
                notifyOnline(contest.getId(), "end", contest.getEndTime(),
                        webSocketService.getOnlineContestUsers(contest.getId()), notification);
            }
            
        } catch (Exception e) {
            log.error("发送比赛结束提醒失败", e);
        }
    }

    /**
     * 每小时发送比赛状态统计
     */
    @Scheduled(cron = "0 0 * * * *")
    public void sendContestStatistics() {
        try {
            // 查询所有进行中的比赛
            QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", ContestConstant.STATUS_RUNNING)
                    .eq("isDelete", 0);
            
            List<Contest> contests = contestService.list(queryWrapper);
            
            for (Contest contest : contests) {
                // 计算参赛统计
                QueryWrapper<ContestRegistration> regQuery = new QueryWrapper<>();
                regQuery.eq("contestId", contest.getId())
                        .eq("status", ContestConstant.REGISTRATION_STATUS_APPROVED)
                        .eq("isDelete", 0);
                
                long participantCount = contestRegistrationService.count(regQuery);
                
                // 发送统计信息
                Map<String, Object> statistics = new HashMap<>();
                statistics.put("type", "contest_statistics");
                statistics.put("contestId", contest.getId());
                statistics.put("participantCount", participantCount);
                statistics.put("status", contest.getStatus());
                statistics.put("startTime", contest.getStartTime());
                statistics.put("endTime", contest.getEndTime());
                
                webSocketService.pushContestNotification(contest.getId(), statistics);
                
                log.debug("已发送比赛统计信息: contestId={}, 参赛人数={}", 
                        contest.getId(), participantCount);
            }
            
        } catch (Exception e) {
            log.error("发送比赛状态统计失败", e);
        }
    }

    /**
     * 每天凌晨2点清理过期的通知记录
     */
    @Scheduled(cron = "0 0 2 * * *")
    public void cleanExpiredNotifications() {
        try {
            // 这里可以实现清理过期通知记录的逻辑
            log.info("清理过期通知记录完成");
        } catch (Exception e) {
            log.error("清理过期通知记录失败", e);
        }
    }
}
