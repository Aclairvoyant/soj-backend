package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sjdddd.sojbackend.model.entity.UnifiedMessage;
import com.sjdddd.sojbackend.model.enums.MessageType;
import com.sjdddd.sojbackend.model.event.MessageEvent;
import com.sjdddd.sojbackend.service.MessageAggregatorService;
import com.sjdddd.sojbackend.service.MessageTemplateService;
import com.sjdddd.sojbackend.service.UnifiedMessageService;
import com.sjdddd.sojbackend.utils.RedisKeyScanner;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 消息聚合器服务实现
 */
@Service
@Slf4j
public class MessageAggregatorServiceImpl implements MessageAggregatorService {

    @Resource
    private UnifiedMessageService unifiedMessageService;

    @Resource
    private MessageTemplateService messageTemplateService;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private RedisKeyScanner redisKeyScanner;

    private static final String AGGREGATE_LOCK_PREFIX = "message:aggregate:lock:";
    private static final String AGGREGATE_STATS_KEY = "message:aggregate:stats";

    @Override
    public boolean canAggregate(MessageEvent event) {
        if (event == null || event.getMessageType() == null) {
            return false;
        }

        MessageType messageType = event.getMessageType();
        
        // 检查消息类型是否支持聚合
        if (!messageType.isAggregatable()) {
            return false;
        }

        // 检查必要的聚合数据
        String aggregateKey = generateAggregateKey(event);
        return aggregateKey != null && !aggregateKey.trim().isEmpty();
    }

    @Override
    public String generateAggregateKey(MessageEvent event) {
        if (event == null || event.getMessageType() == null) {
            return null;
        }

        MessageType messageType = event.getMessageType();
        Long recipientId = event.getRecipientId();
        Long sourceId = event.getSourceId();

        switch (messageType) {
            case LIKE_POST:
            case FAVOUR_POST:
                // 聚合键：消息类型_接收者_帖子ID
                return String.format("%s_%d_%d", messageType.getCode(), recipientId, sourceId);
                
            case FOLLOW_USER:
                // 聚合键：消息类型_接收者
                return String.format("%s_%d", messageType.getCode(), recipientId);
                
            case CONTEST_RANKING_UPDATE:
                // 聚合键：消息类型_接收者_比赛ID
                return String.format("%s_%d_%d", messageType.getCode(), recipientId, sourceId);
                
            default:
                return null;
        }
    }

    @Override
    public UnifiedMessage aggregateEvents(String aggregateKey, List<MessageEvent> events) {
        if (events == null || events.isEmpty()) {
            return null;
        }

        try {
            // 获取最新事件作为基础
            MessageEvent latestEvent = events.get(events.size() - 1);
            
            // 创建聚合消息
            UnifiedMessage message = new UnifiedMessage();
            message.setMessageTypeEnum(latestEvent.getMessageType());
            message.setSenderId(latestEvent.getSenderId());
            message.setRecipientId(latestEvent.getRecipientId());
            message.setSourceType(latestEvent.getSourceType());
            message.setSourceId(latestEvent.getSourceId());
            message.setUrl(latestEvent.generateUrl());
            message.setAggregateKey(aggregateKey);
            message.setAggregateCount(events.size());
            message.setStatus(0); // 未读
            message.setCreateTime(events.get(0).getTimestamp());
            message.setUpdateTime(latestEvent.getTimestamp());

            // 生成聚合内容
            String content = getAggregatedContent(
                    latestEvent.getMessageType(), 
                    events.size(), 
                    latestEvent.getData()
            );
            message.setContent(content);

            return message;

        } catch (Exception e) {
            log.error("聚合消息事件失败: aggregateKey={}", aggregateKey, e);
            return null;
        }
    }

    @Override
    public boolean updateAggregatedMessage(String aggregateKey, MessageEvent newEvent) {
        String lockKey = AGGREGATE_LOCK_PREFIX + aggregateKey;
        
        try {
            // 获取分布式锁
            Boolean lockAcquired = redisTemplate.opsForValue()
                    .setIfAbsent(lockKey, "1", 30, TimeUnit.SECONDS);
            
            if (!lockAcquired) {
                log.warn("获取聚合锁失败: {}", aggregateKey);
                return false;
            }

            try {
                // 查找现有聚合消息
                Date windowStart = new Date(System.currentTimeMillis() - 
                        newEvent.getMessageType().getAggregateWindow() * 60 * 1000L);

                LambdaQueryWrapper<UnifiedMessage> query = new LambdaQueryWrapper<>();
                query.eq(UnifiedMessage::getAggregateKey, aggregateKey)
                     .eq(UnifiedMessage::getStatus, 0)
                     .eq(UnifiedMessage::getIsDelete, 0)
                     .ge(UnifiedMessage::getCreateTime, windowStart)
                     .orderByDesc(UnifiedMessage::getUpdateTime)
                     .last("LIMIT 1");

                UnifiedMessage existingMessage = unifiedMessageService.getOne(query);

                if (existingMessage != null) {
                    // 更新现有聚合消息
                    existingMessage.setAggregateCount(existingMessage.getAggregateCount() + 1);
                    existingMessage.setUpdateTime(newEvent.getTimestamp());

                    // 更新内容
                    String newContent = getAggregatedContent(
                            newEvent.getMessageType(),
                            existingMessage.getAggregateCount(),
                            newEvent.getData()
                    );
                    existingMessage.setContent(newContent);

                    boolean updated = unifiedMessageService.updateById(existingMessage);
                    
                    if (updated) {
                        // 更新统计
                        updateAggregateStats(newEvent.getMessageType(), "updated");
                        log.info("更新聚合消息成功: aggregateKey={}, count={}", 
                                aggregateKey, existingMessage.getAggregateCount());
                    }
                    
                    return updated;
                } else {
                    // 创建新的聚合消息
                    UnifiedMessage newMessage = aggregateEvents(aggregateKey, Arrays.asList(newEvent));
                    if (newMessage != null) {
                        boolean saved = unifiedMessageService.save(newMessage);
                        if (saved) {
                            updateAggregateStats(newEvent.getMessageType(), "created");
                            log.info("创建聚合消息成功: aggregateKey={}", aggregateKey);
                        }
                        return saved;
                    }
                    return false;
                }

            } finally {
                // 释放锁
                redisTemplate.delete(lockKey);
            }

        } catch (Exception e) {
            log.error("更新聚合消息失败: aggregateKey={}", aggregateKey, e);
            return false;
        }
    }

    @Override
    public boolean isWithinAggregateWindow(MessageType messageType, Date lastMessageTime) {
        if (messageType == null || lastMessageTime == null) {
            return false;
        }

        int windowMinutes = messageType.getAggregateWindow();
        if (windowMinutes <= 0) {
            return false;
        }

        long windowMillis = windowMinutes * 60 * 1000L;
        long timeDiff = System.currentTimeMillis() - lastMessageTime.getTime();
        
        return timeDiff <= windowMillis;
    }

    @Override
    public String getAggregatedContent(MessageType messageType, int count, Map<String, Object> latestData) {
        if (count <= 1) {
            return messageTemplateService.generateMessageContent(messageType, latestData);
        }

        return messageTemplateService.generateAggregatedContent(messageType, count, latestData);
    }

    @Override
    public void cleanExpiredAggregateLocks() {
        try {
            Set<String> keys = redisKeyScanner.scanKeys(AGGREGATE_LOCK_PREFIX + "*");
            if (keys != null && !keys.isEmpty()) {
                // Redis会自动过期，这里只是记录日志
                log.debug("发现聚合锁数量: {}", keys.size());
            }
        } catch (Exception e) {
            log.error("清理过期聚合锁失败", e);
        }
    }

    @Override
    public Map<String, Object> getAggregateStatistics() {
        Map<String, Object> stats = new HashMap<>();
        
        try {
            // 从Redis获取统计信息
            Map<Object, Object> redisStats = redisTemplate.opsForHash().entries(AGGREGATE_STATS_KEY);
            
            for (Map.Entry<Object, Object> entry : redisStats.entrySet()) {
                stats.put(entry.getKey().toString(), entry.getValue());
            }
            
            // 添加当前时间戳
            stats.put("lastUpdated", new Date());
            
        } catch (Exception e) {
            log.error("获取聚合统计失败", e);
        }
        
        return stats;
    }

    /**
     * 更新聚合统计
     */
    private void updateAggregateStats(MessageType messageType, String action) {
        try {
            String key = messageType.getCode() + "_" + action;
            redisTemplate.opsForHash().increment(AGGREGATE_STATS_KEY, key, 1);
            redisTemplate.expire(AGGREGATE_STATS_KEY, 7, TimeUnit.DAYS);
        } catch (Exception e) {
            log.warn("更新聚合统计失败: messageType={}, action={}", messageType, action, e);
        }
    }
}
