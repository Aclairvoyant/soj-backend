package com.sjdddd.sojbackend.websocket;

import com.alibaba.fastjson.JSON;
import com.sjdddd.sojbackend.manager.WebSocketSessionManager;
import com.sjdddd.sojbackend.utils.ApplicationContextUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.websocket.*;
import javax.websocket.server.PathParam;
import javax.websocket.server.ServerEndpoint;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 通用WebSocket处理器
 * 用于处理普通消息推送（非比赛相关）
 */
@Component
@ServerEndpoint("/websocket/general/{userId}")
@Slf4j
public class GeneralWebSocketHandler {

    /**
     * 获取WebSocket会话管理器
     */
    private WebSocketSessionManager getSessionManager() {
        return ApplicationContextUtils.getBean(WebSocketSessionManager.class);
    }

    @OnOpen
    public void onOpen(Session session, @PathParam("userId") String userId) {
        try {
            Long userIdLong = Long.parseLong(userId);

            // 调试日志：检查ApplicationContext是否可用
            log.info("ApplicationContext可用: {}", ApplicationContextUtils.getApplicationContext() != null);
            
            // 使用会话管理器添加会话
            WebSocketSessionManager sessionManager = getSessionManager();
            log.info("获取到SessionManager: {}", sessionManager != null);
            
            sessionManager.addGeneralSession(userIdLong, session);

            log.info("通用WebSocket连接建立: userId={}, sessionId={}", userId, session.getId());

            // 发送连接成功消息
            Map<String, Object> connectionData = new HashMap<>();
            connectionData.put("type", "connection");
            connectionData.put("status", "connected");
            connectionData.put("userId", userIdLong);
            connectionData.put("timestamp", System.currentTimeMillis());

            session.getAsyncRemote().sendText(JSON.toJSONString(connectionData));

        } catch (Exception e) {
            log.error("建立WebSocket连接失败: userId={}", userId, e);
            try {
                session.close();
            } catch (IOException ex) {
                log.error("关闭WebSocket连接失败", ex);
            }
        }
    }

    @OnClose
    public void onClose(Session session, @PathParam("userId") String userId) {
        try {
            Long userIdLong = Long.parseLong(userId);

            // 使用会话管理器移除会话
            getSessionManager().removeGeneralSession(userIdLong, session);

            log.info("通用WebSocket连接关闭: userId={}, sessionId={}", userId, session.getId());
        } catch (Exception e) {
            log.error("关闭WebSocket连接失败: userId={}", userId, e);
        }
    }

    @OnMessage
    public void onMessage(String message, Session session) {
        try {
            // 处理客户端发送的消息
            Map<String, Object> messageMap = JSON.parseObject(message, Map.class);
            String type = (String) messageMap.get("type");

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
        log.error("WebSocket发生错误: sessionId={}", session.getId(), error);
    }

    /**
     * 处理ping消息
     */
    private void handlePing(Session session) {
        try {
            Map<String, Object> pongData = new HashMap<>();
            pongData.put("type", "pong");
            pongData.put("timestamp", System.currentTimeMillis());
            session.getAsyncRemote().sendText(JSON.toJSONString(pongData));
        } catch (Exception e) {
            log.error("发送pong消息失败", e);
        }
    }

    /**
     * 处理心跳消息
     */
    private void handleHeartbeat(Session session) {
        try {
            Map<String, Object> heartbeatData = new HashMap<>();
            heartbeatData.put("type", "heartbeat_ack");
            heartbeatData.put("timestamp", System.currentTimeMillis());
            session.getAsyncRemote().sendText(JSON.toJSONString(heartbeatData));
        } catch (Exception e) {
            log.error("发送心跳响应失败", e);
        }
    }

    /**
     * 发送消息给指定用户
     */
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

    /**
     * 广播消息给所有在线用户
     */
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

    /**
     * 获取在线用户数量
     */
    public static int getOnlineUserCount() {
        try {
            WebSocketSessionManager sessionManager = ApplicationContextUtils.getBean(WebSocketSessionManager.class);
            return sessionManager.getOnlineUsers().size();
        } catch (Exception e) {
            log.error("获取在线用户数量失败", e);
            return 0;
        }
    }

    /**
     * 获取在线用户列表
     */
    public static Set<Long> getOnlineUsers() {
        try {
            WebSocketSessionManager sessionManager = ApplicationContextUtils.getBean(WebSocketSessionManager.class);
            return sessionManager.getOnlineUsers();
        } catch (Exception e) {
            log.error("获取在线用户列表失败", e);
            return java.util.Collections.emptySet();
        }
    }

    /**
     * 检查用户是否在线
     */
    public static boolean isUserOnline(Long userId) {
        try {
            WebSocketSessionManager sessionManager = ApplicationContextUtils.getBean(WebSocketSessionManager.class);
            return sessionManager.isUserOnline(userId);
        } catch (Exception e) {
            log.error("检查用户在线状态失败: userId={}", userId, e);
            return false;
        }
    }

    /**
     * 强制断开用户连接
     */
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

    /**
     * 获取连接统计信息
     */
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
