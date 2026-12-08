package com.sjdddd.sojbackend.service;

import java.util.Map;
import java.util.Set;

/**
 * WebSocket服务
 */
public interface WebSocketService {

    /**
     * 推送排名更新
     */
    void pushRankingUpdate(Long contestId, Object ranking);

    /**
     * 推送比赛状态更新
     */
    void pushContestStatusUpdate(Long contestId, Object status);

    /**
     * 推送提交结果
     */
    void pushSubmitResult(Long contestId, Long userId, Object result);

    /**
     * 推送比赛通知
     */
    void pushContestNotification(Long contestId, Object notification);

    /**
     * 向指定比赛的所有用户广播消息
     */
    void broadcastToContest(Long contestId, String message);

    /**
     * 向指定用户发送消息
     */
    void sendToUser(Long contestId, Long userId, String message);

    /**
     * 获取连接统计信息
     */
    Map<String, Object> getConnectionStats();

    /** 当前网关上连接该比赛的用户；不含仅连接其他比赛的会话。 */
    Set<Long> getOnlineContestUsers(Long contestId);

    /**
     * 获取指定比赛的连接数
     */
    long getContestConnectionCount(Long contestId);

    /**
     * 关闭指定比赛的所有连接
     */
    void closeContestConnections(Long contestId);
}
