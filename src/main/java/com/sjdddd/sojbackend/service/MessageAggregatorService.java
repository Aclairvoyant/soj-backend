package com.sjdddd.sojbackend.service;

import com.sjdddd.sojbackend.model.entity.UnifiedMessage;
import com.sjdddd.sojbackend.model.enums.MessageType;
import com.sjdddd.sojbackend.model.event.MessageEvent;

import java.util.List;

/**
 * 消息聚合器服务接口
 */
public interface MessageAggregatorService {
    
    /**
     * 检查消息是否可以聚合
     */
    boolean canAggregate(MessageEvent event);
    
    /**
     * 生成聚合键
     */
    String generateAggregateKey(MessageEvent event);
    
    /**
     * 聚合消息事件
     */
    UnifiedMessage aggregateEvents(String aggregateKey, List<MessageEvent> events);
    
    /**
     * 更新聚合消息
     */
    boolean updateAggregatedMessage(String aggregateKey, MessageEvent newEvent);
    
    /**
     * 检查聚合时间窗口
     */
    boolean isWithinAggregateWindow(MessageType messageType, java.util.Date lastMessageTime);
    
    /**
     * 获取聚合消息内容
     */
    String getAggregatedContent(MessageType messageType, int count, java.util.Map<String, Object> latestData);
    
    /**
     * 清理过期的聚合锁
     */
    void cleanExpiredAggregateLocks();
    
    /**
     * 获取聚合统计信息
     */
    java.util.Map<String, Object> getAggregateStatistics();
}
