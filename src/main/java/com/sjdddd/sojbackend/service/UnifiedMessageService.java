package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.IService;
import com.sjdddd.sojbackend.model.entity.UnifiedMessage;
import com.sjdddd.sojbackend.model.enums.MessageCategory;
import com.sjdddd.sojbackend.model.enums.MessageType;
import com.sjdddd.sojbackend.model.event.MessageEvent;
import com.sjdddd.sojbackend.model.vo.UnifiedMessageVO;

import java.util.List;

/**
 * 统一消息服务接口
 */
public interface UnifiedMessageService extends IService<UnifiedMessage> {
    
    // ========== 消息发送 ==========
    
    /**
     * 发送单条消息
     */
    boolean sendMessage(MessageEvent event);
    
    /**
     * 批量发送消息
     */
    boolean sendBatchMessages(List<MessageEvent> events);
    
    /**
     * 发送聚合消息
     */
    boolean sendAggregatedMessage(String aggregateKey, List<MessageEvent> events);
    
    /**
     * 发送模板消息
     */
    boolean sendTemplateMessage(MessageType messageType, Long senderId, Long recipientId, 
                               String templateCode, Object templateData);
    
    // ========== 消息查询 ==========
    
    /**
     * 分页查询用户消息
     */
    Page<UnifiedMessageVO> pageUserMessages(Long userId, MessageCategory category, 
                                           Integer status, int pageNum, int pageSize);
    
    /**
     * 获取用户未读消息列表
     */
    List<UnifiedMessageVO> getUserUnreadMessages(Long userId, MessageCategory category, int limit);
    
    /**
     * 获取用户未读消息数量
     */
    long getUserUnreadCount(Long userId, MessageCategory category);
    
    /**
     * 获取用户各分类未读消息数量
     */
    java.util.Map<MessageCategory, Long> getUserUnreadCountByCategory(Long userId);
    
    // ========== 消息操作 ==========
    
    /**
     * 标记消息为已读
     */
    boolean markAsRead(Long messageId, Long userId);

    boolean markAsUnread(Long messageId, Long userId);
    
    /**
     * 批量标记消息为已读
     */
    boolean markBatchAsRead(List<Long> messageIds, Long userId);
    
    /**
     * 标记所有消息为已读
     */
    boolean markAllAsRead(Long userId, MessageCategory category);
    
    /**
     * 删除消息
     */
    boolean deleteMessage(Long messageId, Long userId);
    
    /**
     * 批量删除消息
     */
    boolean batchDeleteMessages(List<Long> messageIds, Long userId);
    
    /**
     * 清空所有消息
     */
    boolean clearAllMessages(Long userId, MessageCategory category);
    
    // ========== 消息聚合 ==========
    
    /**
     * 检查是否需要聚合消息
     */
    boolean shouldAggregateMessage(MessageEvent event);
    
    /**
     * 聚合相似消息
     */
    UnifiedMessage aggregateMessages(String aggregateKey, List<UnifiedMessage> messages);
    
    /**
     * 更新聚合消息
     */
    boolean updateAggregatedMessage(String aggregateKey, MessageEvent newEvent);
    
    // ========== 实时推送 ==========
    
    /**
     * 推送实时消息
     */
    void pushRealTimeMessage(UnifiedMessage message);
    
    /**
     * 推送给指定用户
     */
    void pushToUser(Long userId, UnifiedMessage message);
    
    /**
     * 推送给比赛参与者
     */
    void pushToContest(Long contestId, UnifiedMessage message);
    
    // ========== 消息统计 ==========
    
    /**
     * 获取消息发送统计
     */
    java.util.Map<String, Object> getMessageStatistics(Long userId, int days);
    
    /**
     * 获取系统消息统计
     */
    java.util.Map<String, Object> getSystemMessageStatistics(int days);
    
    // ========== 消息清理 ==========
    
    /**
     * 清理过期消息
     */
    int cleanExpiredMessages();
    
    /**
     * 清理已删除消息
     */
    int cleanDeletedMessages(int days);
}
