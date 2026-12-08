package com.sjdddd.sojbackend.websocket;

import jakarta.websocket.*;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 比赛WebSocket处理器
 */
@Component
@ServerEndpoint(value = "/websocket/contest/{contestId}/{userId}", configurator = WebSocketAuthConfigurator.class)
@Slf4j
public class ContestWebSocketHandler {

    private static final JsonMapper JSON_MAPPER = JsonMapper.shared();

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
    private static final Map<Long, Set<String>> onlineUsers = new ConcurrentHashMap<>();

    /**
     * Redis模板（静态注入）
     */
    private static RedisTemplate<String, Object> redisTemplate;

    @Autowired
    public void setRedisTemplate(RedisTemplate<String, Object> redisTemplate) {
        ContestWebSocketHandler.redisTemplate = redisTemplate;
    }

    private static com.sjdddd.sojbackend.service.ContestAccessService accessService;
    private static com.sjdddd.sojbackend.service.UserService userService;
    @Autowired public void setAccessService(com.sjdddd.sojbackend.service.ContestAccessService service) { accessService=service; }
    @Autowired public void setUserService(com.sjdddd.sojbackend.service.UserService service) { userService=service; }

    private static final String ONLINE_USERS_KEY = "push:online:users";

    @OnOpen
    public void onOpen(Session session, @PathParam("contestId") String contestId, @PathParam("userId") String userId) {
        try {
            Long contestIdLong = Long.parseLong(contestId);
            Long pathUserId = Long.parseLong(userId);
            Long authenticatedUserId = (Long) session.getUserProperties().get(WebSocketAuthConfigurator.LOGIN_USER_ID_KEY);
            if (authenticatedUserId == null || !authenticatedUserId.equals(pathUserId)) {
                log.warn("拒绝未授权或身份不匹配的比赛WebSocket连接: contestId={}, pathUserId={}, sessionUserId={}, sessionId={}",
                        contestIdLong, pathUserId, authenticatedUserId, session.getId());
                closeQuietly(session, new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "未登录或用户身份不匹配"));
                return;
            }

            try { accessService.requireRead(contestIdLong, userService.getById(authenticatedUserId)); }
            catch (com.sjdddd.sojbackend.exception.BusinessException e) {
                closeQuietly(session, new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "无比赛访问权限"));
                return;
            }
            String sessionKey = contestId + ":" + session.getId();

            sessions.put(sessionKey, session);
            contestSessions.put(session.getId(), contestIdLong);
            userSessions.put(session.getId(), authenticatedUserId);
            onlineUsers.computeIfAbsent(authenticatedUserId, k -> ConcurrentHashMap.newKeySet()).add(session.getId());

            updateOnlineUserStatus(authenticatedUserId, true);

            log.info("WebSocket连接建立: contestId={}, userId={}, sessionId={}", contestId, authenticatedUserId, session.getId());

            Map<String, Object> connectionData = new HashMap<>();
            connectionData.put("contestId", contestIdLong);
            sendMessage(session, createMessage("connection", "connected", connectionData));

        } catch (NumberFormatException e) {
            log.error("无效的比赛ID或用户ID: contestId={}, userId={}", contestId, userId, e);
            closeQuietly(session, new CloseReason(CloseReason.CloseCodes.PROTOCOL_ERROR, "连接参数无效"));
        }
    }

    @OnClose
    public void onClose(Session session, @PathParam("contestId") String contestId, @PathParam("userId") String userId) {
        String sessionKey = contestId + ":" + session.getId();
        sessions.remove(sessionKey);

        Long userIdLong = userSessions.remove(session.getId());
        contestSessions.remove(session.getId());

        if (userIdLong != null) onlineUsers.computeIfPresent(userIdLong, (id, ids) -> {
            ids.remove(session.getId());
            if (ids.isEmpty()) { updateOnlineUserStatus(id, false); return null; }
            return ids;
        });

        log.info("WebSocket连接关闭: contestId={}, userId={}, sessionId={}", contestId, userId, session.getId());
    }

    @OnMessage
    public void onMessage(String message, Session session) {
        try {
            Long authenticatedUserId = (Long) session.getUserProperties().get(WebSocketAuthConfigurator.LOGIN_USER_ID_KEY);
            if (authenticatedUserId == null) {
                closeQuietly(session, new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "未认证会话"));
                return;
            }

            Map<String, Object> messageMap = JSON_MAPPER.readValue(message, new TypeReference<Map<String, Object>>() {});
            String type = messageMap != null ? (String) messageMap.get("type") : null;
            if (type == null) {
                return;
            }

            switch (type) {
                case "auth":
                    handleAuth(session, authenticatedUserId, messageMap);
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
        log.error("WebSocket错误: sessionId={}", session != null ? session.getId() : "unknown", error);
    }

    /**
     * 处理用户认证（禁止客户端通过 JSON payload 伪造他人 userId）
     */
    private void handleAuth(Session session, Long authenticatedUserId, Map<String, Object> messageMap) {
        try {
            Object claimedUserIdObj = messageMap.get("userId");
            if (claimedUserIdObj != null) {
                Long claimedUserId = Long.parseLong(claimedUserIdObj.toString());
                if (!authenticatedUserId.equals(claimedUserId)) {
                    log.warn("拒绝客户端伪造WebSocket认证身份: sessionUserId={}, claimedUserId={}, sessionId={}",
                            authenticatedUserId, claimedUserId, session.getId());
                    Map<String, Object> errorData = new HashMap<>();
                    errorData.put("error", "用户身份校验失败");
                    sendMessage(session, createMessage("auth", "failed", errorData));
                    return;
                }
            }

            userSessions.put(session.getId(), authenticatedUserId);
            Map<String, Object> authData = new HashMap<>();
            authData.put("userId", authenticatedUserId);
            sendMessage(session, createMessage("auth", "success", authData));
            log.info("用户认证校验通过: userId={}, sessionId={}", authenticatedUserId, session.getId());
        } catch (Exception e) {
            log.error("用户认证失败", e);
            Map<String, Object> errorData = new HashMap<>();
            errorData.put("error", "认证失败");
            sendMessage(session, createMessage("auth", "failed", errorData));
        }
    }

    private void handlePing(Session session) {
        Map<String, Object> pingData = new HashMap<>();
        pingData.put("timestamp", System.currentTimeMillis());
        sendMessage(session, createMessage("pong", "success", pingData));
    }

    private static void closeQuietly(Session session, CloseReason reason) {
        try {
            if (session != null && session.isOpen()) {
                session.close(reason);
            }
        } catch (IOException ex) {
            log.error("关闭WebSocket连接失败", ex);
        }
    }

    public static void pushRankingUpdate(Long contestId, Object ranking) {
        String message = JSON_MAPPER.writeValueAsString(createMessage("ranking_update", "success", ranking));
        broadcastToContest(contestId, message);
    }

    public static void pushContestStatusUpdate(Long contestId, Object status) {
        String message = JSON_MAPPER.writeValueAsString(createMessage("contest_status_update", "success", status));
        broadcastToContest(contestId, message);
    }

    public static void pushSubmitResult(Long contestId, Long userId, Object result) {
        String message = JSON_MAPPER.writeValueAsString(createMessage("submit_result", "success", result));
        sendToUser(contestId, userId, message);
    }

    public static void pushContestNotification(Long contestId, Object notification) {
        String message = JSON_MAPPER.writeValueAsString(createMessage("contest_notification", "success", notification));
        broadcastToContest(contestId, message);
    }

    public static void broadcastToContest(Long contestId, String message) {
        sessions.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(contestId + ":"))
                .forEach(entry -> {
                    try {
                        Session session = entry.getValue();
                        if (session.isOpen()) {
                            try { accessService.requireRead(contestId,userService.getById(userSessions.get(session.getId()))); }
                            catch (com.sjdddd.sojbackend.exception.BusinessException e) {
                                closeQuietly(session,new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY,"无比赛访问权限"));return;
                            }
                            session.getAsyncRemote().sendText(message);
                        }
                    } catch (Exception e) {
                        log.error("广播消息失败", e);
                    }
                });
    }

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
                                accessService.requireRead(contestId, userService.getById(userId));
                                session.getAsyncRemote().sendText(message);
                            } catch (com.sjdddd.sojbackend.exception.BusinessException e) {
                                closeQuietly(session, new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "无比赛访问权限"));
                            } catch (Exception e) {
                                log.error("发送消息失败", e);
                            }
                        }
                    }
                });
    }

    private void sendMessage(Session session, Map<String, Object> message) {
        try {
            if (session.isOpen()) {
                session.getAsyncRemote().sendText(JSON_MAPPER.writeValueAsString(message));
            }
        } catch (Exception e) {
            log.error("发送消息失败", e);
        }
    }

    public static Map<String, Object> createMessage(String type, String status, Object data) {
        Map<String, Object> message = new HashMap<>();
        message.put("type", type);
        message.put("status", status);
        message.put("data", data);
        message.put("timestamp", System.currentTimeMillis());
        return message;
    }

    public static Map<String, Object> getConnectionStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalConnections", sessions.size());
        stats.put("authenticatedUsers", userSessions.size());
        stats.put("activeContests", Math.toIntExact(contestSessions.values().stream().distinct().count()));
        return stats;
    }

    public static Set<Long> getOnlineContestUsers(Long contestId) {
        return contestSessions.entrySet().stream().filter(e -> contestId.equals(e.getValue()))
                .map(e -> userSessions.get(e.getKey())).filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
    }

    public static long getContestConnectionCount(Long contestId) {
        return sessions.keySet().stream()
                .filter(key -> key.startsWith(contestId + ":"))
                .count();
    }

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

    public static Set<Long> getOnlineUsers() {
        return onlineUsers.keySet();
    }

    public static boolean isUserOnline(Long userId) {
        return onlineUsers.containsKey(userId);
    }

    public static Session getUserSession(Long userId) {
        Set<String> ids = onlineUsers.get(userId);
        return ids == null ? null : sessions.values().stream().filter(s -> ids.contains(s.getId()) && s.isOpen()).findFirst().orElse(null);
    }
}
