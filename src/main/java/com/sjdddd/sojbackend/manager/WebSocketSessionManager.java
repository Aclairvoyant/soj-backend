package com.sjdddd.sojbackend.manager;

import com.sjdddd.sojbackend.service.OnlineUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import jakarta.websocket.Session;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket会话管理器
 * 用于管理WebSocket连接和在线用户状态
 */
@Component
@Slf4j
public class WebSocketSessionManager {

    @Resource
    private OnlineUserService onlineUserService;

    /**
     * 比赛WebSocket会话：key为 contestId:sessionId，value为Session
     */
    private final Map<String, Session> contestSessions = new ConcurrentHashMap<>();

    /**
     * 通用WebSocket会话：key为userId，value为Session
     */
    private final Map<Long, Session> generalSessions = new ConcurrentHashMap<>();

    /**
     * 用户会话映射：key为sessionId，value为userId
     */
    private final Map<String, Long> sessionUserMap = new ConcurrentHashMap<>();

    /**
     * 比赛会话映射：key为sessionId，value为contestId
     */
    private final Map<String, Long> sessionContestMap = new ConcurrentHashMap<>();

    /**
     * 添加比赛WebSocket会话
     */
    public void addContestSession(Long contestId, Long userId, Session session) {
        String sessionKey = contestId + ":" + session.getId();
        contestSessions.put(sessionKey, session);
        sessionUserMap.put(session.getId(), userId);
        sessionContestMap.put(session.getId(), contestId);

        // 更新在线状态
        onlineUserService.updateOnlineStatus(userId, true);

        log.info("添加比赛WebSocket会话: contestId={}, userId={}, sessionId={}", contestId, userId, session.getId());
    }

    /**
     * 移除比赛WebSocket会话
     */
    public void removeContestSession(Long contestId, Session session) {
        String sessionKey = contestId + ":" + session.getId();
        contestSessions.remove(sessionKey);

        Long userId = sessionUserMap.remove(session.getId());
        sessionContestMap.remove(session.getId());

        if (userId != null) {
            // 检查用户是否还有其他会话，如果没有则设为离线
            boolean hasOtherSessions = sessionUserMap.containsValue(userId) || generalSessions.containsKey(userId);
            if (!hasOtherSessions) {
                onlineUserService.updateOnlineStatus(userId, false);
            }
        }

        log.info("移除比赛WebSocket会话: contestId={}, sessionId={}", contestId, session.getId());
    }

    /**
     * 添加通用WebSocket会话
     */
    public void addGeneralSession(Long userId, Session session) {
        generalSessions.put(userId, session);
        onlineUserService.updateOnlineStatus(userId, true);

        log.info("添加通用WebSocket会话: userId={}, sessionId={}", userId, session.getId());
    }

    /**
     * 移除通用WebSocket会话
     */
    public void removeGeneralSession(Long userId, Session session) {
        generalSessions.remove(userId);

        // 检查用户是否还有其他会话，如果没有则设为离线
        boolean hasOtherSessions = sessionUserMap.containsValue(userId);
        if (!hasOtherSessions) {
            onlineUserService.updateOnlineStatus(userId, false);
        }

        log.info("移除通用WebSocket会话: userId={}, sessionId={}", userId, session.getId());
    }

    /**
     * 获取用户的通用会话
     */
    public Session getGeneralSession(Long userId) {
        return generalSessions.get(userId);
    }

    /**
     * 获取指定比赛的所有会话
     */
    public Map<String, Session> getContestSessions(Long contestId) {
        Map<String, Session> result = new ConcurrentHashMap<>();
        String prefix = contestId + ":";

        contestSessions.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(prefix))
                .forEach(entry -> result.put(entry.getKey(), entry.getValue()));

        return result;
    }

    /**
     * 获取用户在指定比赛中的会话
     */
    public Session getUserContestSession(Long contestId, Long userId) {
        return sessionUserMap.entrySet().stream()
                .filter(entry -> entry.getValue().equals(userId))
                .map(Map.Entry::getKey)
                .filter(sessionId -> contestId.equals(sessionContestMap.get(sessionId)))
                .map(sessionId -> contestSessions.get(contestId + ":" + sessionId))
                .filter(session -> session != null && session.isOpen())
                .findFirst()
                .orElse(null);
    }

    /**
     * 检查用户是否在线
     */
    public boolean isUserOnline(Long userId) {
        return onlineUserService.isUserOnline(userId);
    }

    /**
     * 获取在线用户列表（通用会话）
     */
    public Set<Long> getOnlineUsers() {
        return generalSessions.keySet();
    }

    /**
     * 获取连接统计信息
     */
    public Map<String, Object> getConnectionStats() {
        Map<String, Object> stats = new ConcurrentHashMap<>();
        stats.put("totalContestConnections", contestSessions.size());
        stats.put("totalGeneralConnections", generalSessions.size());
        stats.put("authenticatedUsers", sessionUserMap.size());
        stats.put("activeContests", sessionContestMap.values().stream().distinct().count());
        stats.put("onlineUserCount", onlineUserService.getOnlineUserCount());
        return stats;
    }

    /**
     * 获取指定比赛的连接数
     */
    public long getContestConnectionCount(Long contestId) {
        String prefix = contestId + ":";
        return contestSessions.keySet().stream()
                .filter(key -> key.startsWith(prefix))
                .count();
    }
}
