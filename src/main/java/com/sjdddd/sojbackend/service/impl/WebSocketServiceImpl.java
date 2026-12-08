package com.sjdddd.sojbackend.service.impl;

import com.sjdddd.sojbackend.service.WebSocketService;
import com.sjdddd.sojbackend.websocket.ContestWebSocketHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * WebSocket服务实现
 */
@Service
@Slf4j
public class WebSocketServiceImpl implements WebSocketService {

    @Override
    public void pushRankingUpdate(Long contestId, Object ranking) {
        try {
            ContestWebSocketHandler.pushRankingUpdate(contestId, ranking);
            log.info("推送排名更新成功: contestId={}", contestId);
        } catch (Exception e) {
            log.error("推送排名更新失败: contestId={}", contestId, e);
        }
    }

    @Override
    public void pushContestStatusUpdate(Long contestId, Object status) {
        try {
            ContestWebSocketHandler.pushContestStatusUpdate(contestId, status);
            log.info("推送比赛状态更新成功: contestId={}", contestId);
        } catch (Exception e) {
            log.error("推送比赛状态更新失败: contestId={}", contestId, e);
        }
    }

    @Override
    public void pushSubmitResult(Long contestId, Long userId, Object result) {
        try {
            ContestWebSocketHandler.pushSubmitResult(contestId, userId, result);
            log.info("推送提交结果成功: contestId={}, userId={}", contestId, userId);
        } catch (Exception e) {
            log.error("推送提交结果失败: contestId={}, userId={}", contestId, userId, e);
        }
    }

    @Override
    public void pushContestNotification(Long contestId, Object notification) {
        try {
            ContestWebSocketHandler.pushContestNotification(contestId, notification);
            log.info("推送比赛通知成功: contestId={}", contestId);
        } catch (Exception e) {
            log.error("推送比赛通知失败: contestId={}", contestId, e);
        }
    }

    @Override
    public void broadcastToContest(Long contestId, String message) {
        try {
            ContestWebSocketHandler.broadcastToContest(contestId, message);
            log.debug("广播消息成功: contestId={}", contestId);
        } catch (Exception e) {
            log.error("广播消息失败: contestId={}", contestId, e);
        }
    }

    @Override
    public void sendToUser(Long contestId, Long userId, String message) {
        try {
            ContestWebSocketHandler.sendToUser(contestId, userId, message);
            log.debug("发送用户消息成功: contestId={}, userId={}", contestId, userId);
        } catch (Exception e) {
            log.error("发送用户消息失败: contestId={}, userId={}", contestId, userId, e);
        }
    }

    @Override
    public Map<String, Object> getConnectionStats() {
        return ContestWebSocketHandler.getConnectionStats();
    }

    @Override
    public java.util.Set<Long> getOnlineContestUsers(Long contestId) {
        return ContestWebSocketHandler.getOnlineContestUsers(contestId);
    }

    @Override
    public long getContestConnectionCount(Long contestId) {
        return ContestWebSocketHandler.getContestConnectionCount(contestId);
    }

    @Override
    public void closeContestConnections(Long contestId) {
        try {
            ContestWebSocketHandler.closeContestConnections(contestId);
            log.info("关闭比赛连接成功: contestId={}", contestId);
        } catch (Exception e) {
            log.error("关闭比赛连接失败: contestId={}", contestId, e);
        }
    }
}
