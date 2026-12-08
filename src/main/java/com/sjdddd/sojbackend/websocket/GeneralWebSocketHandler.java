package com.sjdddd.sojbackend.websocket;

import com.sjdddd.sojbackend.manager.WebSocketSessionManager;
import com.sjdddd.sojbackend.utils.ApplicationContextUtils;
import jakarta.websocket.*;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 通用WebSocket处理器
 * 用于处理普通消息推送（非比赛相关）
 */
@Component
@ServerEndpoint(value = "/websocket/general/{userId}", configurator = WebSocketAuthConfigurator.class)
@Slf4j
public class GeneralWebSocketHandler {

    private static final JsonMapper JSON_MAPPER = JsonMapper.shared();

    private WebSocketSessionManager getSessionManager() {
        return ApplicationContextUtils.getBean(WebSocketSessionManager.class);
    }

    @OnOpen
    public void onOpen(Session session, @PathParam("userId") String userId) {
        try {
            Long pathUserId = Long.parseLong(userId);
            Long authenticatedUserId = (Long) session.getUserProperties().get(WebSocketAuthConfigurator.LOGIN_USER_ID_KEY);
            if (authenticatedUserId == null || !authenticatedUserId.equals(pathUserId)) {
                log.warn("拒绝未授权或身份不匹配的通用WebSocket连接: pathUserId={}, sessionUserId={}, sessionId={}",
                        pathUserId, authenticatedUserId, session.getId());
                closeQuietly(session, new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "未登录或用户身份不匹配"));
                return;
            }

            WebSocketSessionManager sessionManager = getSessionManager();
            sessionManager.addGeneralSession(authenticatedUserId, session);

            log.info("通用WebSocket连接建立: userId={}, sessionId={}", authenticatedUserId, session.getId());

            Map<String, Object> connectionData = new HashMap<>();
            connectionData.put("type", "connection");
            connectionData.put("status", "connected");
            connectionData.put("userId", authenticatedUserId);
            connectionData.put("timestamp", System.currentTimeMillis());

            session.getAsyncRemote().sendText(JSON_MAPPER.writeValueAsString(connectionData));

        } catch (Exception e) {
            log.error("建立WebSocket连接失败: userId={}", userId, e);
            closeQuietly(session, new CloseReason(CloseReason.CloseCodes.PROTOCOL_ERROR, "连接参数无效"));
        }
    }

    @OnClose
    public void onClose(Session session, @PathParam("userId") String userId) {
        try {
            Long pathUserId = Long.parseLong(userId);
            Long authenticatedUserId = (Long) session.getUserProperties().get(WebSocketAuthConfigurator.LOGIN_USER_ID_KEY);
            if (authenticatedUserId == null || !authenticatedUserId.equals(pathUserId)) {
                return;
            }

            getSessionManager().removeGeneralSession(authenticatedUserId, session);
            log.info("通用WebSocket连接关闭: userId={}, sessionId={}", authenticatedUserId, session.getId());
        } catch (Exception e) {
            log.error("关闭WebSocket连接失败: userId={}", userId, e);
        }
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
                case "ping":
                    handlePing(session);
                    break;
                case "heartbeat":
                    handleHeartbeat(session);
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
        log.error("WebSocket发生错误: sessionId={}", session != null ? session.getId() : "unknown", error);
    }

    private void handlePing(Session session) {
        try {
            Map<String, Object> pongData = new HashMap<>();
            pongData.put("type", "pong");
            pongData.put("timestamp", System.currentTimeMillis());
            session.getAsyncRemote().sendText(JSON_MAPPER.writeValueAsString(pongData));
        } catch (Exception e) {
            log.error("发送pong消息失败", e);
        }
    }

    private void handleHeartbeat(Session session) {
        try {
            Map<String, Object> heartbeatData = new HashMap<>();
            heartbeatData.put("type", "heartbeat_ack");
            heartbeatData.put("timestamp", System.currentTimeMillis());
            session.getAsyncRemote().sendText(JSON_MAPPER.writeValueAsString(heartbeatData));
        } catch (Exception e) {
            log.error("发送心跳响应失败", e);
        }
    }

    private void closeQuietly(Session session, CloseReason reason) {
        try {
            if (session != null && session.isOpen()) {
                session.close(reason);
            }
        } catch (IOException ex) {
            log.error("关闭WebSocket连接失败", ex);
        }
    }

    public static void sendToUser(Long userId, String message) {
        try {
            WebSocketSessionManager sessionManager = ApplicationContextUtils.getBean(WebSocketSessionManager.class);
            Session session = sessionManager.getGeneralSession(userId);
            if (session != null && session.isOpen()) {
                session.getAsyncRemote().sendText(message);
                log.debug("发送消息给用户成功: userId={}", userId);
            } else {
                log.debug("用户不在线或连接已关闭: userId={}", userId);
            }
        } catch (Exception e) {
            log.error("发送消息给用户失败: userId={}", userId, e);
        }
    }

    public static void broadcastToAll(String message) {
        try {
            WebSocketSessionManager sessionManager = ApplicationContextUtils.getBean(WebSocketSessionManager.class);
            Set<Long> onlineUsers = sessionManager.getOnlineUsers();

            onlineUsers.forEach(userId -> {
                Session session = sessionManager.getGeneralSession(userId);
                if (session != null && session.isOpen()) {
                    try {
                        session.getAsyncRemote().sendText(message);
                    } catch (Exception e) {
                        log.error("广播消息失败: userId={}", userId, e);
                    }
                }
            });
        } catch (Exception e) {
            log.error("广播消息失败", e);
        }
    }

    public static int getOnlineUserCount() {
        try {
            WebSocketSessionManager sessionManager = ApplicationContextUtils.getBean(WebSocketSessionManager.class);
            return sessionManager.getOnlineUsers().size();
        } catch (Exception e) {
            log.error("获取在线用户数量失败", e);
            return 0;
        }
    }

    public static Set<Long> getOnlineUsers() {
        try {
            WebSocketSessionManager sessionManager = ApplicationContextUtils.getBean(WebSocketSessionManager.class);
            return sessionManager.getOnlineUsers();
        } catch (Exception e) {
            log.error("获取在线用户列表失败", e);
            return Collections.emptySet();
        }
    }

    public static boolean isUserOnline(Long userId) {
        try {
            WebSocketSessionManager sessionManager = ApplicationContextUtils.getBean(WebSocketSessionManager.class);
            return sessionManager.isUserOnline(userId);
        } catch (Exception e) {
            log.error("检查用户在线状态失败: userId={}", userId, e);
            return false;
        }
    }

    public static void disconnectUser(Long userId) {
        try {
            WebSocketSessionManager sessionManager = ApplicationContextUtils.getBean(WebSocketSessionManager.class);
            Session session = sessionManager.getGeneralSession(userId);
            if (session != null) {
                session.close();
                sessionManager.removeGeneralSession(userId, session);
                log.info("强制断开用户连接: userId={}", userId);
            }
        } catch (Exception e) {
            log.error("强制断开用户连接失败: userId={}", userId, e);
        }
    }

    public static Map<String, Object> getConnectionStats() {
        try {
            WebSocketSessionManager sessionManager = ApplicationContextUtils.getBean(WebSocketSessionManager.class);
            return sessionManager.getConnectionStats();
        } catch (Exception e) {
            log.error("获取连接统计信息失败", e);
            Map<String, Object> errorStats = new HashMap<>();
            errorStats.put("error", "无法获取统计信息");
            errorStats.put("timestamp", System.currentTimeMillis());
            return errorStats;
        }
    }
}
