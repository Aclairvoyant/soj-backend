package com.sjdddd.sojbackend.service;

import com.sjdddd.sojbackend.model.entity.UnifiedMessage;
import com.sjdddd.sojbackend.model.enums.MessageType;

import java.util.List;
import java.util.Map;

/**
 * 实时推送服务接口
 */
public interface RealTimePushService {
    
    // ========== 基础推送功能 ==========
    
    /**
     * 推送消息给指定用户
     */
    void pushToUser(Long userId, UnifiedMessage message);
    
    /**
     * 推送消息给多个用户
     */
    void pushToUsers(List<Long> userIds, UnifiedMessage message);
    
    /**
     * 推送消息给比赛参与者
     */
    void pushToContest(Long contestId, UnifiedMessage message);
    
    /**
     * 推送消息给所有在线用户（系统广播）
     */
    void pushToAllOnlineUsers(UnifiedMessage message);
    
    // ========== 管理员紧急通知功能 ==========
    
    /**
     * 管理员发送比赛紧急通知
     */
    boolean sendContestEmergencyNotice(Long adminId, Long contestId, String title, String content, Integer priority);
    
    /**
     * 管理员发送题目修改通知
     */
    boolean sendProblemUpdateNotice(Long adminId, Long contestId, Long questionId, String title, String updateContent, Integer priority);
    
    /**
     * 管理员发送比赛暂停通知
     */
    boolean sendContestPauseNotice(Long adminId, Long contestId, String reason);
    
    /**
     * 管理员发送比赛恢复通知
     */
    boolean sendContestResumeNotice(Long adminId, Long contestId);
    
    /**
     * 管理员发送比赛延期通知
     */
    boolean sendContestExtensionNotice(Long adminId, Long contestId, java.util.Date newEndTime, String reason);
    
    /**
     * 管理员发送系统维护通知
     */
    boolean sendMaintenanceNotice(Long adminId, String title, String content, java.util.Date startTime, java.util.Date endTime);
    
    // ========== 连接管理 ==========
    
    /**
     * 检查用户是否在线
     */
    boolean isUserOnline(Long userId);
    
    /**
     * 获取在线用户列表
     */
    List<Long> getOnlineUsers();
    
    /**
     * 获取比赛在线用户列表
     */
    List<Long> getContestOnlineUsers(Long contestId);
    
    /**
     * 获取连接统计信息
     */
    Map<String, Object> getConnectionStats();
    
    /**
     * 强制断开用户连接
     */
    void disconnectUser(Long userId);
    
    /**
     * 关闭比赛相关连接
     */
    void closeContestConnections(Long contestId);
    
    // ========== 离线消息处理 ==========
    
    /**
     * 处理离线消息
     */
    void handleOfflineMessage(Long userId, UnifiedMessage message);
    
    /**
     * 获取用户离线期间的消息
     */
    List<UnifiedMessage> getOfflineMessages(Long userId, java.util.Date lastOnlineTime);
    
    /**
     * 推送离线消息摘要
     */
    void pushOfflineMessageSummary(Long userId);
    
    // ========== 消息优先级处理 ==========
    
    /**
     * 推送高优先级消息
     */
    void pushHighPriorityMessage(Long userId, UnifiedMessage message);
    
    /**
     * 推送紧急消息（立即推送，忽略用户设置）
     */
    void pushEmergencyMessage(Long userId, UnifiedMessage message);
    
    /**
     * 批量推送紧急消息
     */
    void pushEmergencyMessageToUsers(List<Long> userIds, UnifiedMessage message);
    
    // ========== 推送设置 ==========
    
    /**
     * 更新用户推送设置
     */
    boolean updateUserPushSettings(Long userId, Map<String, Object> settings);
    
    /**
     * 获取用户推送设置
     */
    Map<String, Object> getUserPushSettings(Long userId);
    
    /**
     * 检查用户是否允许接收指定类型的推送
     */
    boolean isUserAllowPush(Long userId, MessageType messageType);
}
