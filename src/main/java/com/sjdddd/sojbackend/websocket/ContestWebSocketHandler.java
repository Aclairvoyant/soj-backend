package com.sjdddd.sojbackend.websocket;

import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import javax.websocket.*;
import javax.websocket.server.PathParam;
import javax.websocket.server.ServerEndpoint;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 比赛WebSocket处理器
 */
@Component
@ServerEndpoint("/websocket/contest/{contestId}/{userId}")
@Slf4j
public class ContestWebSocketHandler {

    /**
     * 存储会话信息：key为 contestId:sessionId，value为Session
     */
    private static final Map<String, Session> sessions = new ConcurrentHashMap<>();

    /**
     * 存储用户信息：key为sessionId，value为userId
     */
    private static final Map<String, Long> userSessions = new ConcurrentHashMap<>();

    /**
     * 存储比赛信息：key为sessionId，value为contestId
     */
    private static final Map<String, Long> contestSessions = new ConcurrentHashMap<>();

    /**
     * 存储在线用户：key为userId，value为sessionId
     */
    private static final Map<Long, String> onlineUsers = new ConcurrentHashMap<>();

    /**
     * Redis模板（静态注入）
     */
    private static RedisTemplate<String, Object> redisTemplate;

    @Autowired
    public void setRedisTemplate(RedisTemplate<String, Object> redisTemplate) {
        ContestWebSocketHandler.redisTemplate = redisTemplate;
    }

    private static final String ONLINE_USERS_KEY = "push:online:users";

    @OnOpen
    public void onOpen(Session session, @PathParam("contestId") String contestId, @PathParam("userId") String userId) {
        try {
            Long contestIdLong = Long.parseLong(contestId);
            Long userIdLong = Long.parseLong(userId);
            String sessionKey = contestId + ":" + session.getId();

            sessions.put(sessionKey, session);
            contestSessions.put(session.getId(), contestIdLong);
            userSessions.put(session.getId(), userIdLong);
            onlineUsers.put(userIdLong, session.getId());

            // 同时更新Redis中的在线用户状态
            updateOnlineUserStatus(userIdLong, true);

            log.info("WebSocket连接建立: contestId={}, userId={}, sessionId={}", contestId, userId, session.getId());

            // 发送连接成功消息
            Map<String, Object> connectionData = new HashMap<>();
            connectionData.put("contestId", contestIdLong);
            sendMessage(session, createMessage("connection", "connected", connectionData));

        } catch (NumberFormatException e) {
            log.error("无效的比赛ID: {}", contestId, e);
            try {
                session.close();
            } catch (IOException ex) {
                log.error("关闭WebSocket连接失败", ex);
            }
        }
    }

    @OnClose
    public void onClose(Session session, @PathParam("contestId") String contestId, @PathParam("userId") String userId) {
        String sessionKey = contestId + ":" + session.getId();
        sessions.remove(sessionKey);

        Long userIdLong = userSessions.remove(session.getId());
        contestSessions.remove(session.getId());

        if (userIdLong != null) {
            onlineUsers.remove(userIdLong);
            // 更新Redis中的在线用户状态
            updateOnlineUserStatus(userIdLong, false);
        }

        log.info("WebSocket连接关闭: contestId={}, userId={}, sessionId={}", contestId, userId, session.getId());
    }

    @OnMessage
    public void onMessage(String message, Session session) {
        try {
            // 处理客户端发送的消息
            Map<String, Object> messageMap = JSON.parseObject(message, Map.class);
            String type = (String) messageMap.get("type");

            switch (type) {
                case "auth":
                    handleAuth(session, messageMap);
                    break;
                case "ping":
                    handlePing(session);
                    break;
                default:
                    log.warn("未知消息类型: {}", type);
            }
        } catch (Exception e) {
            log.error("处理WebSocket消息失败", e);
        }
    }

    @OnError
    public void onError(Session session, Throwable error) {
        log.error("WebSocket错误: sessionId={}", session.getId(), error);
    }

    /**
     * 处理用户认证
     */
    private void handleAuth(Session session, Map<String, Object> messageMap) {
        try {
            Object userIdObj = messageMap.get("userId");
            if (userIdObj != null) {
                Long userId = Long.parseLong(userIdObj.toString());
                userSessions.put(session.getId(), userId);

                Map<String, Object> authData = new HashMap<>();
                authData.put("userId", userId);
                sendMessage(session, createMessage("auth", "success", authData));
                log.info("用户认证成功: userId={}, sessionId={}", userId, session.getId());
            }
        } catch (Exception e) {
            log.error("用户认证失败", e);
            Map<String, Object> errorData = new HashMap<>();
            errorData.put("error", "认证失败");
            sendMessage(session, createMessage("auth", "failed", errorData));
        }
    }

    /**
     * 处理心跳
     */
    private void handlePing(Session session) {
        Map<String, Object> pingData = new HashMap<>();
        pingData.put("timestamp", System.currentTimeMillis());
        sendMessage(session, createMessage("pong", "success", pingData));
    }

    /**
     * 推送排名更新
     */
    public static void pushRankingUpdate(Long contestId, Object ranking) {
        String message = JSON.toJSONString(createMessage("ranking_update", "success", ranking));
        broadcastToContest(contestId, message);
    }

    /**
     * 推送比赛状态更新
     */
    public static void pushContestStatusUpdate(Long contestId, Object status) {
        String message = JSON.toJSONString(createMessage("contest_status_update", "success", status));
        broadcastToContest(contestId, message);
    }

    /**
     * 推送提交结果
     */
    public static void pushSubmitResult(Long contestId, Long userId, Object result) {
        String message = JSON.toJSONString(createMessage("submit_result", "success", result));
        sendToUser(contestId, userId, message);
    }

    /**
     * 推送比赛通知
     */
    public static void pushContestNotification(Long contestId, Object notification) {
        String message = JSON.toJSONString(createMessage("contest_notification", "success", notification));
        broadcastToContest(contestId, message);
    }

    /**
     * 向指定比赛的所有用户广播消息
     */
    public static void broadcastToContest(Long contestId, String message) {
        sessions.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(contestId + ":"))
                .forEach(entry -> {
                    try {
                        Session session = entry.getValue();
                        if (session.isOpen()) {
                            session.getBasicRemote().sendText(message);
                        }
                    } catch (IOException e) {
                        log.error("广播消息失败", e);
                    }
                });
    }

    /**
     * 向指定用户发送消息
     */
    public static void sendToUser(Long contestId, Long userId, String message) {
        userSessions.entrySet().stream()
                .filter(entry -> entry.getValue().equals(userId))
                .forEach(entry -> {
                    String sessionId = entry.getKey();
                    Long sessionContestId = contestSessions.get(sessionId);

                    if (contestId.equals(sessionContestId)) {
                        String sessionKey = contestId + ":" + sessionId;
                        Session session = sessions.get(sessionKey);

                        if (session != null && session.isOpen()) {
                            try {
                                session.getBasicRemote().sendText(message);
                            } catch (IOException e) {
                                log.error("发送消息失败", e);
                            }
                        }
                    }
                });
    }

    /**
     * 向指定会话发送消息
     */
    private void sendMessage(Session session, Map<String, Object> message) {
        try {
            if (session.isOpen()) {
                session.getBasicRemote().sendText(JSON.toJSONString(message));
            }
        } catch (IOException e) {
            log.error("发送消息失败", e);
        }
    }

    /**
     * 创建消息格式
     */
    public static Map<String, Object> createMessage(String type, String status, Object data) {
        Map<String, Object> message = new HashMap<>();
        message.put("type", type);
        message.put("status", status);
        message.put("data", data);
        message.put("timestamp", System.currentTimeMillis());
        return message;
    }

    /**
     * 获取连接统计信息
     */
    public static Map<String, Object> getConnectionStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalConnections", sessions.size());
        stats.put("authenticatedUsers", userSessions.size());
        stats.put("activeContests", Math.toIntExact(contestSessions.values().stream().distinct().count()));
        return stats;
    }

    /**
     * 获取指定比赛的连接数
     */
    public static long getContestConnectionCount(Long contestId) {
        return sessions.keySet().stream()
                .filter(key -> key.startsWith(contestId + ":"))
                .count();
    }

    /**
     * 关闭指定比赛的所有连接
     */
    public static void closeContestConnections(Long contestId) {
        sessions.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(contestId + ":"))
                .forEach(entry -> {
                    try {
                        Session session = entry.getValue();
                        if (session.isOpen()) {
                            session.close();
                        }
                    } catch (IOException e) {
                        log.error("关闭连接失败", e);
                    }
                });
    }

    /**
     * 更新在线用户状态
     */
    private static void updateOnlineUserStatus(Long userId, boolean online) {
        try {
            if (redisTemplate != null) {
                if (online) {
                    redisTemplate.opsForSet().add(ONLINE_USERS_KEY, userId.toString());
                } else {
                    redisTemplate.opsForSet().remove(ONLINE_USERS_KEY, userId.toString());
                }
            }
        } catch (Exception e) {
            log.error("更新在线用户状态失败: userId={}, online={}", userId, online, e);
        }
    }

    /**
     * 获取在线用户列表
     */
    public static java.util.Set<Long> getOnlineUsers() {
        return onlineUsers.keySet();
    }

    /**
     * 检查用户是否在线
     */
    public static boolean isUserOnline(Long userId) {
        return onlineUsers.containsKey(userId);
    }

    /**
     * 获取用户的WebSocket会话
     */
    public static Session getUserSession(Long userId) {
        String sessionId = onlineUsers.get(userId);
        if (sessionId != null) {
            return sessions.values().stream()
                    .filter(session -> session.getId().equals(sessionId))
                    .findFirst()
                    .orElse(null);
        }
        return null;
    }
}
