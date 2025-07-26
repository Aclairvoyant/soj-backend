package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.mapper.UnifiedMessageMapper;
import com.sjdddd.sojbackend.model.entity.UnifiedMessage;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.enums.MessageCategory;
import com.sjdddd.sojbackend.model.enums.MessageType;
import com.sjdddd.sojbackend.model.event.AdminMessageEvent;
import com.sjdddd.sojbackend.model.event.MessageEvent;
import com.sjdddd.sojbackend.model.event.MessagePushEvent;
import com.sjdddd.sojbackend.model.vo.UnifiedMessageVO;
import com.sjdddd.sojbackend.service.MessageTemplateService;
import com.sjdddd.sojbackend.service.UnifiedMessageService;
import com.sjdddd.sojbackend.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 统一消息服务实现
 */
@Service
@Slf4j
public class UnifiedMessageServiceImpl extends ServiceImpl<UnifiedMessageMapper, UnifiedMessage>
        implements UnifiedMessageService {

    @Resource
    private MessageTemplateService messageTemplateService;

    @Resource
    private UserService userService;

    @Resource
    private ApplicationEventPublisher eventPublisher;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    private static final String UNREAD_COUNT_KEY = "message:unread:count:";
    private static final String AGGREGATE_LOCK_KEY = "message:aggregate:lock:";

    @Override
    @Transactional
    public boolean sendMessage(MessageEvent event) {
        try {
            // 处理广播消息
            if (event instanceof AdminMessageEvent && ((AdminMessageEvent) event).isBroadcast()) {
                return sendBroadcastMessage((AdminMessageEvent) event);
            }
            
            // 检查是否需要聚合
            if (shouldAggregateMessage(event)) {
                return updateAggregatedMessage(event.generateAggregateKey(), event);
            }

            // 创建消息实体
            UnifiedMessage message = createMessageFromEvent(event);

            // 保存消息
            boolean saved = this.save(message);
            if (!saved) {
                log.error("保存消息失败: {}", event);
                return false;
            }

            // 更新未读计数缓存
            updateUnreadCountCache(message.getRecipientId(), message.getCategoryEnum(), 1);

            // 实时推送
            if (message.getIsRealtime() == 1) {
                publishPushEvent(MessagePushEvent.PushType.TO_USER, message.getRecipientId(), message);
            }

            log.info("消息发送成功: messageId={}, type={}, recipient={}",
                    message.getId(), message.getMessageType(), message.getRecipientId());
            return true;

        } catch (Exception e) {
            log.error("发送消息失败: {}", event, e);
            return false;
        }
    }

    @Override
    @Transactional
    public boolean sendBatchMessages(List<MessageEvent> events) {
        if (events == null || events.isEmpty()) {
            return true;
        }

        try {
            // 按聚合键分组
            Map<String, List<MessageEvent>> aggregateGroups = events.stream()
                    .filter(this::shouldAggregateMessage)
                    .collect(Collectors.groupingBy(MessageEvent::generateAggregateKey));

            // 处理聚合消息
            for (Map.Entry<String, List<MessageEvent>> entry : aggregateGroups.entrySet()) {
                sendAggregatedMessage(entry.getKey(), entry.getValue());
            }

            // 处理非聚合消息
            List<UnifiedMessage> nonAggregateMessages = events.stream()
                    .filter(event -> !shouldAggregateMessage(event))
                    .map(this::createMessageFromEvent)
                    .collect(Collectors.toList());

            if (!nonAggregateMessages.isEmpty()) {
                boolean saved = this.saveBatch(nonAggregateMessages);
                if (!saved) {
                    log.error("批量保存消息失败");
                    return false;
                }

                // 批量更新缓存和推送
                for (UnifiedMessage message : nonAggregateMessages) {
                    updateUnreadCountCache(message.getRecipientId(), message.getCategoryEnum(), 1);
                    if (message.getIsRealtime() == 1) {
                        publishPushEvent(MessagePushEvent.PushType.TO_USER, message.getRecipientId(), message);
                    }
                }
            }

            log.info("批量发送消息成功: 总数={}, 聚合组数={}, 非聚合数={}",
                    events.size(), aggregateGroups.size(), nonAggregateMessages.size());
            return true;

        } catch (Exception e) {
            log.error("批量发送消息失败", e);
            return false;
        }
    }

    @Override
    @Transactional
    public boolean sendAggregatedMessage(String aggregateKey, List<MessageEvent> events) {
        if (events == null || events.isEmpty()) {
            return true;
        }

        try {
            // 获取分布式锁
            String lockKey = AGGREGATE_LOCK_KEY + aggregateKey;
            Boolean lockAcquired = redisTemplate.opsForValue().setIfAbsent(lockKey, "1", 30, TimeUnit.SECONDS);
            if (!lockAcquired) {
                log.warn("获取聚合锁失败: {}", aggregateKey);
                return false;
            }

            try {
                // 查找现有聚合消息
                LambdaQueryWrapper<UnifiedMessage> query = new LambdaQueryWrapper<>();
                query.eq(UnifiedMessage::getAggregateKey, aggregateKey)
                     .eq(UnifiedMessage::getStatus, 0)
                     .eq(UnifiedMessage::getIsDelete, 0)
                     .orderByDesc(UnifiedMessage::getCreateTime)
                     .last("LIMIT 1");

                UnifiedMessage existingMessage = this.getOne(query);
                MessageEvent latestEvent = events.get(events.size() - 1);

                if (existingMessage != null) {
                    // 更新现有聚合消息
                    existingMessage.setAggregateCount(existingMessage.getAggregateCount() + events.size());
                    existingMessage.setUpdateTime(new Date());

                    // 更新内容
                    String aggregatedContent = messageTemplateService.generateAggregatedContent(
                            latestEvent.getMessageType(), existingMessage.getAggregateCount(), latestEvent.getData());
                    existingMessage.setContent(aggregatedContent);

                    this.updateById(existingMessage);

                    // 实时推送更新
                    if (existingMessage.getIsRealtime() == 1) {
                        publishPushEvent(MessagePushEvent.PushType.TO_USER, existingMessage.getRecipientId(), existingMessage);
                    }
                } else {
                    // 创建新的聚合消息
                    UnifiedMessage newMessage = createMessageFromEvent(latestEvent);
                    newMessage.setAggregateKey(aggregateKey);
                    newMessage.setAggregateCount(events.size());

                    if (events.size() > 1) {
                        String aggregatedContent = messageTemplateService.generateAggregatedContent(
                                latestEvent.getMessageType(), events.size(), latestEvent.getData());
                        newMessage.setContent(aggregatedContent);
                    }

                    this.save(newMessage);
                    updateUnreadCountCache(newMessage.getRecipientId(), newMessage.getCategoryEnum(), 1);

                    if (newMessage.getIsRealtime() == 1) {
                        publishPushEvent(MessagePushEvent.PushType.TO_USER, newMessage.getRecipientId(), newMessage);
                    }
                }

                return true;

            } finally {
                // 释放锁
                redisTemplate.delete(lockKey);
            }

        } catch (Exception e) {
            log.error("发送聚合消息失败: aggregateKey={}", aggregateKey, e);
            return false;
        }
    }

    @Override
    public boolean sendTemplateMessage(MessageType messageType, Long senderId, Long recipientId,
                                     String templateCode, Object templateData) {
        try {
            UnifiedMessage message = messageTemplateService.createMessageFromTemplate(
                    templateCode, messageType, senderId, recipientId, templateData);

            if (message == null) {
                log.error("创建模板消息失败: templateCode={}", templateCode);
                return false;
            }

            boolean saved = this.save(message);
            if (saved) {
                updateUnreadCountCache(recipientId, message.getCategoryEnum(), 1);
                if (message.getIsRealtime() == 1) {
                    publishPushEvent(MessagePushEvent.PushType.TO_USER, recipientId, message);
                }
            }

            return saved;

        } catch (Exception e) {
            log.error("发送模板消息失败: templateCode={}", templateCode, e);
            return false;
        }
    }

    /**
     * 从事件创建消息实体
     */
    private UnifiedMessage createMessageFromEvent(MessageEvent event) {
        UnifiedMessage message = new UnifiedMessage();
        message.setMessageTypeEnum(event.getMessageType());
        message.setSenderId(event.getSenderId());
        message.setRecipientId(event.getRecipientId());
        message.setSourceType(event.getSourceType());
        message.setSourceId(event.getSourceId());
        message.setUrl(event.generateUrl());
        message.setStatus(0); // 未读
        message.setCreateTime(event.getTimestamp());

        // 设置标题 - 从事件数据中获取
        Object titleObj = event.getData().get("title");
        if (titleObj != null) {
            message.setTitle(titleObj.toString());
        }

        // 使用模板生成内容
        String content = messageTemplateService.generateMessageContent(
                event.getMessageType(), event.getData());
        message.setContent(content);

        return message;
    }

    /**
     * 发送广播消息
     */
    private boolean sendBroadcastMessage(AdminMessageEvent broadcastEvent) {
        try {
            // 获取所有活跃用户
            LambdaQueryWrapper<User> userQuery = new LambdaQueryWrapper<>();
            userQuery.eq(User::getUserRole, "user")
                     .eq(User::getIsDelete, 0);
            
            List<User> activeUsers = userService.list(userQuery);
            
            if (activeUsers.isEmpty()) {
                log.warn("没有找到活跃用户，广播消息发送失败");
                return false;
            }
            
            log.info("开始发送广播消息给 {} 个用户", activeUsers.size());

            // 为每个用户创建消息记录
            List<UnifiedMessage> messages = new ArrayList<>();
            for (User user : activeUsers) {
                // 创建个人消息事件
                MessageEvent personalEvent = new MessageEvent() {
                    @Override
                    public String generateAggregateKey() {
                        return broadcastEvent.generateAggregateKey() + "_" + user.getId();
                    }

                    @Override
                    public String generateUrl() {
                        return broadcastEvent.generateUrl();
                    }
                };
                
                // 复制广播事件的属性到个人事件
                personalEvent.setMessageType(broadcastEvent.getMessageType());
                personalEvent.setSenderId(broadcastEvent.getSenderId());
                personalEvent.setRecipientId(user.getId());
                personalEvent.setSourceType(broadcastEvent.getSourceType());
                personalEvent.setSourceId(broadcastEvent.getSourceId());
                personalEvent.setTimestamp(broadcastEvent.getTimestamp());
                personalEvent.setData(broadcastEvent.getData());
                
                // 创建消息实体
                UnifiedMessage message = createMessageFromEvent(personalEvent);
                messages.add(message);
            }

            // 批量保存消息
            boolean saved = this.saveBatch(messages);
            if (!saved) {
                log.error("批量保存广播消息失败");
                return false;
            }

            // 更新未读计数并发送推送通知
            for (UnifiedMessage message : messages) {
                // 更新未读计数缓存
                updateUnreadCountCache(message.getRecipientId(), message.getCategoryEnum(), 1);

                // 实时推送
                if (message.getIsRealtime() == 1) {
                    publishPushEvent(MessagePushEvent.PushType.TO_USER, message.getRecipientId(), message);
                }
            }

            log.info("广播消息发送成功: 发送给 {} 个用户", messages.size());
            return true;
            
        } catch (Exception e) {
            log.error("发送广播消息失败: {}", broadcastEvent, e);
            return false;
        }
    }

    /**
     * 更新未读计数缓存
     */
    private void updateUnreadCountCache(Long userId, MessageCategory category, int delta) {
        try {
            String key = UNREAD_COUNT_KEY + userId + ":" + category.getCode();
            redisTemplate.opsForValue().increment(key, delta);
            redisTemplate.expire(key, 7, TimeUnit.DAYS);
        } catch (Exception e) {
            log.warn("更新未读计数缓存失败: userId={}, category={}", userId, category, e);
        }
    }

    // ========== 消息查询方法 ==========

    @Override
    public Page<UnifiedMessageVO> pageUserMessages(Long userId, MessageCategory category,
                                                  Integer status, int pageNum, int pageSize) {
        LambdaQueryWrapper<UnifiedMessage> query = new LambdaQueryWrapper<>();
        query.eq(UnifiedMessage::getRecipientId, userId)
             .eq(UnifiedMessage::getIsDelete, 0);

        if (category != null) {
            query.eq(UnifiedMessage::getCategory, category.getCode());
        }
        if (status != null) {
            query.eq(UnifiedMessage::getStatus, status);
        }

        query.orderByDesc(UnifiedMessage::getCreateTime);

        Page<UnifiedMessage> messagePage = this.page(new Page<>(pageNum, pageSize), query);

        // 转换为VO
        Page<UnifiedMessageVO> voPage = new Page<>();
        BeanUtils.copyProperties(messagePage, voPage);

        List<UnifiedMessageVO> voList = messagePage.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());
        voPage.setRecords(voList);

        return voPage;
    }

    @Override
    public List<UnifiedMessageVO> getUserUnreadMessages(Long userId, MessageCategory category, int limit) {
        LambdaQueryWrapper<UnifiedMessage> query = new LambdaQueryWrapper<>();
        query.eq(UnifiedMessage::getRecipientId, userId)
             .eq(UnifiedMessage::getStatus, 0)
             .eq(UnifiedMessage::getIsDelete, 0);

        if (category != null) {
            query.eq(UnifiedMessage::getCategory, category.getCode());
        }

        query.orderByDesc(UnifiedMessage::getCreateTime)
             .last("LIMIT " + limit);

        return this.list(query).stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());
    }

    @Override
    public long getUserUnreadCount(Long userId, MessageCategory category) {
        // 先尝试从缓存获取
        try {
            String key = UNREAD_COUNT_KEY + userId + ":" + category.getCode();
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                return Long.parseLong(cached.toString());
            }
        } catch (Exception e) {
            log.warn("获取缓存未读计数失败: userId={}, category={}", userId, category, e);
        }

        // 从数据库查询
        LambdaQueryWrapper<UnifiedMessage> query = new LambdaQueryWrapper<>();
        query.eq(UnifiedMessage::getRecipientId, userId)
             .eq(UnifiedMessage::getStatus, 0)
             .eq(UnifiedMessage::getIsDelete, 0);

        if (category != null) {
            query.eq(UnifiedMessage::getCategory, category.getCode());
        }

        long count = this.count(query);

        // 更新缓存
        try {
            String key = UNREAD_COUNT_KEY + userId + ":" + category.getCode();
            redisTemplate.opsForValue().set(key, String.valueOf(count), 7, TimeUnit.DAYS);
        } catch (Exception e) {
            log.warn("更新未读计数缓存失败: userId={}, category={}", userId, category, e);
        }

        return count;
    }

    @Override
    public Map<MessageCategory, Long> getUserUnreadCountByCategory(Long userId) {
        Map<MessageCategory, Long> result = new HashMap<>();

        for (MessageCategory category : MessageCategory.values()) {
            long count = getUserUnreadCount(userId, category);
            result.put(category, count);
        }

        return result;
    }

    // ========== 消息操作方法 ==========

    @Override
    @Transactional
    public boolean markAsRead(Long messageId, Long userId) {
        LambdaUpdateWrapper<UnifiedMessage> update = new LambdaUpdateWrapper<>();
        update.eq(UnifiedMessage::getId, messageId)
              .eq(UnifiedMessage::getRecipientId, userId)
              .eq(UnifiedMessage::getStatus, 0)
              .set(UnifiedMessage::getStatus, 1)
              .set(UnifiedMessage::getReadTime, new Date());

        boolean updated = this.update(update);
        if (updated) {
            // 更新缓存
            UnifiedMessage message = this.getById(messageId);
            if (message != null) {
                updateUnreadCountCache(userId, message.getCategoryEnum(), -1);
            }
        }

        return updated;
    }

    @Override
    @Transactional
    public boolean markBatchAsRead(List<Long> messageIds, Long userId) {
        if (messageIds == null || messageIds.isEmpty()) {
            return true;
        }

        LambdaUpdateWrapper<UnifiedMessage> update = new LambdaUpdateWrapper<>();
        update.in(UnifiedMessage::getId, messageIds)
              .eq(UnifiedMessage::getRecipientId, userId)
              .eq(UnifiedMessage::getStatus, 0)
              .set(UnifiedMessage::getStatus, 1)
              .set(UnifiedMessage::getReadTime, new Date());

        boolean updated = this.update(update);
        if (updated) {
            // 更新缓存 - 按分类统计
            Map<MessageCategory, Integer> categoryCount = new HashMap<>();
            List<UnifiedMessage> messages = this.listByIds(messageIds);
            for (UnifiedMessage message : messages) {
                if (message.getRecipientId().equals(userId) && message.getStatus() == 0) {
                    MessageCategory category = message.getCategoryEnum();
                    categoryCount.put(category, categoryCount.getOrDefault(category, 0) + 1);
                }
            }

            for (Map.Entry<MessageCategory, Integer> entry : categoryCount.entrySet()) {
                updateUnreadCountCache(userId, entry.getKey(), -entry.getValue());
            }
        }

        return updated;
    }

    @Override
    @Transactional
    public boolean markAllAsRead(Long userId, MessageCategory category) {
        LambdaUpdateWrapper<UnifiedMessage> update = new LambdaUpdateWrapper<>();
        update.eq(UnifiedMessage::getRecipientId, userId)
              .eq(UnifiedMessage::getStatus, 0)
              .eq(UnifiedMessage::getIsDelete, 0)
              .set(UnifiedMessage::getStatus, 1)
              .set(UnifiedMessage::getReadTime, new Date());

        if (category != null) {
            update.eq(UnifiedMessage::getCategory, category.getCode());
        }

        boolean updated = this.update(update);
        if (updated) {
            // 清空缓存
            if (category != null) {
                String key = UNREAD_COUNT_KEY + userId + ":" + category.getCode();
                redisTemplate.opsForValue().set(key, "0", 7, TimeUnit.DAYS);
            } else {
                for (MessageCategory cat : MessageCategory.values()) {
                    String key = UNREAD_COUNT_KEY + userId + ":" + cat.getCode();
                    redisTemplate.opsForValue().set(key, "0", 7, TimeUnit.DAYS);
                }
            }
        }

        return updated;
    }

    @Override
    @Transactional
    public boolean deleteMessage(Long messageId, Long userId) {
        LambdaUpdateWrapper<UnifiedMessage> update = new LambdaUpdateWrapper<>();
        update.eq(UnifiedMessage::getId, messageId)
              .eq(UnifiedMessage::getRecipientId, userId)
              .set(UnifiedMessage::getStatus, 2);

        boolean updated = this.update(update);
        if (updated) {
            // 如果是未读消息，更新缓存
            UnifiedMessage message = this.getById(messageId);
            if (message != null && message.getStatus() == 0) {
                updateUnreadCountCache(userId, message.getCategoryEnum(), -1);
            }
        }

        return updated;
    }

    @Override
    @Transactional
    public boolean batchDeleteMessages(List<Long> messageIds, Long userId) {
        if (messageIds == null || messageIds.isEmpty()) {
            return true;
        }

        // 先查询要删除的消息
        List<UnifiedMessage> messages = this.listByIds(messageIds);
        Map<MessageCategory, Integer> unreadCount = new HashMap<>();

        for (UnifiedMessage message : messages) {
            if (message.getRecipientId().equals(userId) && message.getStatus() == 0) {
                MessageCategory category = message.getCategoryEnum();
                unreadCount.put(category, unreadCount.getOrDefault(category, 0) + 1);
            }
        }

        LambdaUpdateWrapper<UnifiedMessage> update = new LambdaUpdateWrapper<>();
        update.in(UnifiedMessage::getId, messageIds)
              .eq(UnifiedMessage::getRecipientId, userId)
              .set(UnifiedMessage::getStatus, 2);

        boolean updated = this.update(update);
        if (updated) {
            // 更新缓存
            for (Map.Entry<MessageCategory, Integer> entry : unreadCount.entrySet()) {
                updateUnreadCountCache(userId, entry.getKey(), -entry.getValue());
            }
        }

        return updated;
    }

    @Override
    @Transactional
    public boolean clearAllMessages(Long userId, MessageCategory category) {
        // 先统计未读数量
        long unreadCount = getUserUnreadCount(userId, category);

        LambdaUpdateWrapper<UnifiedMessage> update = new LambdaUpdateWrapper<>();
        update.eq(UnifiedMessage::getRecipientId, userId)
              .eq(UnifiedMessage::getIsDelete, 0)
              .set(UnifiedMessage::getStatus, 2);

        if (category != null) {
            update.eq(UnifiedMessage::getCategory, category.getCode());
        }

        boolean updated = this.update(update);
        if (updated && unreadCount > 0) {
            // 清空缓存
            if (category != null) {
                String key = UNREAD_COUNT_KEY + userId + ":" + category.getCode();
                redisTemplate.opsForValue().set(key, "0", 7, TimeUnit.DAYS);
            } else {
                for (MessageCategory cat : MessageCategory.values()) {
                    String key = UNREAD_COUNT_KEY + userId + ":" + cat.getCode();
                    redisTemplate.opsForValue().set(key, "0", 7, TimeUnit.DAYS);
                }
            }
        }

        return updated;
    }

    // ========== 消息聚合方法 ==========

    @Override
    public boolean shouldAggregateMessage(MessageEvent event) {
        return event.getMessageType().isAggregatable();
    }

    @Override
    public UnifiedMessage aggregateMessages(String aggregateKey, List<UnifiedMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return null;
        }

        UnifiedMessage latest = messages.get(0);
        int totalCount = messages.stream().mapToInt(UnifiedMessage::getAggregateCount).sum();

        latest.setAggregateCount(totalCount);
        latest.setUpdateTime(new Date());

        // 生成聚合内容
        String aggregatedContent = messageTemplateService.generateAggregatedContent(
                latest.getMessageTypeEnum(), totalCount, null);
        latest.setContent(aggregatedContent);

        return latest;
    }

    @Override
    @Transactional
    public boolean updateAggregatedMessage(String aggregateKey, MessageEvent newEvent) {
        try {
            // 获取分布式锁
            String lockKey = AGGREGATE_LOCK_KEY + aggregateKey;
            Boolean lockAcquired = redisTemplate.opsForValue().setIfAbsent(lockKey, "1", 30, TimeUnit.SECONDS);
            if (!lockAcquired) {
                log.warn("获取聚合锁失败，降级为普通消息: {}", aggregateKey);
                // 降级为普通消息
                UnifiedMessage message = createMessageFromEvent(newEvent);
                return this.save(message);
            }

            try {
                // 查找现有聚合消息（时间窗口内）
                Date windowStart = new Date(System.currentTimeMillis() -
                        newEvent.getMessageType().getAggregateWindow() * 60 * 1000L);

                LambdaQueryWrapper<UnifiedMessage> query = new LambdaQueryWrapper<>();
                query.eq(UnifiedMessage::getAggregateKey, aggregateKey)
                     .eq(UnifiedMessage::getStatus, 0)
                     .eq(UnifiedMessage::getIsDelete, 0)
                     .ge(UnifiedMessage::getCreateTime, windowStart)
                     .orderByDesc(UnifiedMessage::getCreateTime)
                     .last("LIMIT 1");

                UnifiedMessage existingMessage = this.getOne(query);

                if (existingMessage != null) {
                    // 更新现有聚合消息
                    existingMessage.setAggregateCount(existingMessage.getAggregateCount() + 1);
                    existingMessage.setUpdateTime(new Date());

                    String aggregatedContent = messageTemplateService.generateAggregatedContent(
                            newEvent.getMessageType(), existingMessage.getAggregateCount(), newEvent.getData());
                    existingMessage.setContent(aggregatedContent);

                    boolean updated = this.updateById(existingMessage);
                    if (updated && existingMessage.getIsRealtime() == 1) {
                        publishPushEvent(MessagePushEvent.PushType.TO_USER, existingMessage.getRecipientId(), existingMessage);
                    }
                    return updated;
                } else {
                    // 创建新消息
                    UnifiedMessage newMessage = createMessageFromEvent(newEvent);
                    newMessage.setAggregateKey(aggregateKey);
                    boolean saved = this.save(newMessage);
                    if (saved) {
                        updateUnreadCountCache(newMessage.getRecipientId(), newMessage.getCategoryEnum(), 1);
                        if (newMessage.getIsRealtime() == 1) {
                            publishPushEvent(MessagePushEvent.PushType.TO_USER, newMessage.getRecipientId(), newMessage);
                        }
                    }
                    return saved;
                }

            } finally {
                redisTemplate.delete(lockKey);
            }

        } catch (Exception e) {
            log.error("更新聚合消息失败: aggregateKey={}", aggregateKey, e);
            return false;
        }
    }

    // ========== 实时推送方法 ==========

    @Override
    public void pushRealTimeMessage(UnifiedMessage message) {
        publishPushEvent(MessagePushEvent.PushType.TO_USER, message.getRecipientId(), message);
    }

    @Override
    public void pushToUser(Long userId, UnifiedMessage message) {
        publishPushEvent(MessagePushEvent.PushType.TO_USER, userId, message);
    }

    @Override
    public void pushToContest(Long contestId, UnifiedMessage message) {
        publishPushEvent(MessagePushEvent.PushType.TO_CONTEST, contestId, message);
    }

    // ========== 消息统计方法 ==========

    @Override
    public Map<String, Object> getMessageStatistics(Long userId, int days) {
        Map<String, Object> statistics = new HashMap<>();

        try {
            // 获取总消息数
            LambdaQueryWrapper<UnifiedMessage> totalQuery = new LambdaQueryWrapper<>();
            totalQuery.eq(UnifiedMessage::getRecipientId, userId)
                     .eq(UnifiedMessage::getIsDelete, 0);
            long totalCount = this.count(totalQuery);

            // 获取未读消息数
            LambdaQueryWrapper<UnifiedMessage> unreadQuery = new LambdaQueryWrapper<>();
            unreadQuery.eq(UnifiedMessage::getRecipientId, userId)
                      .eq(UnifiedMessage::getStatus, 0)
                      .eq(UnifiedMessage::getIsDelete, 0);
            long unreadCount = this.count(unreadQuery);

            // 获取最近几天的消息数
            Date startDate = new Date(System.currentTimeMillis() - days * 24 * 60 * 60 * 1000L);
            LambdaQueryWrapper<UnifiedMessage> recentQuery = new LambdaQueryWrapper<>();
            recentQuery.eq(UnifiedMessage::getRecipientId, userId)
                      .eq(UnifiedMessage::getIsDelete, 0)
                      .ge(UnifiedMessage::getCreateTime, startDate);
            long recentCount = this.count(recentQuery);

            statistics.put("totalCount", totalCount);
            statistics.put("unreadCount", unreadCount);
            statistics.put("recentCount", recentCount);
            statistics.put("readRate", totalCount > 0 ? (double)(totalCount - unreadCount) / totalCount : 0.0);
            statistics.put("days", days);
            statistics.put("timestamp", new Date());

        } catch (Exception e) {
            log.error("获取消息统计失败: userId={}", userId, e);
        }

        return statistics;
    }

    @Override
    public Map<String, Object> getSystemMessageStatistics(int days) {
        Map<String, Object> statistics = new HashMap<>();

        try {
            Date startDate = new Date(System.currentTimeMillis() - days * 24 * 60 * 60 * 1000L);

            // 获取系统消息总数
            LambdaQueryWrapper<UnifiedMessage> systemQuery = new LambdaQueryWrapper<>();
            systemQuery.isNull(UnifiedMessage::getSenderId)
                      .eq(UnifiedMessage::getIsDelete, 0)
                      .ge(UnifiedMessage::getCreateTime, startDate);
            long systemCount = this.count(systemQuery);

            // 按分类统计
            Map<String, Long> categoryStats = new HashMap<>();
            for (MessageCategory category : MessageCategory.values()) {
                LambdaQueryWrapper<UnifiedMessage> categoryQuery = new LambdaQueryWrapper<>();
                categoryQuery.isNull(UnifiedMessage::getSenderId)
                           .eq(UnifiedMessage::getCategory, category.getCode())
                           .eq(UnifiedMessage::getIsDelete, 0)
                           .ge(UnifiedMessage::getCreateTime, startDate);
                long count = this.count(categoryQuery);
                categoryStats.put(category.getCode(), count);
            }

            statistics.put("totalSystemMessages", systemCount);
            statistics.put("categoryStatistics", categoryStats);
            statistics.put("days", days);
            statistics.put("timestamp", new Date());

        } catch (Exception e) {
            log.error("获取系统消息统计失败", e);
        }

        return statistics;
    }

    // ========== 消息清理方法 ==========

    @Override
    public int cleanExpiredMessages() {
        try {
            LambdaQueryWrapper<UnifiedMessage> query = new LambdaQueryWrapper<>();
            query.isNotNull(UnifiedMessage::getExpireTime)
                 .lt(UnifiedMessage::getExpireTime, new Date());

            List<UnifiedMessage> expiredMessages = this.list(query);
            if (!expiredMessages.isEmpty()) {
                List<Long> expiredIds = expiredMessages.stream()
                        .map(UnifiedMessage::getId)
                        .collect(Collectors.toList());

                boolean removed = this.removeByIds(expiredIds);
                if (removed) {
                    log.info("清理过期消息成功: 数量={}", expiredIds.size());
                    return expiredIds.size();
                }
            }

        } catch (Exception e) {
            log.error("清理过期消息失败", e);
        }

        return 0;
    }

    @Override
    public int cleanDeletedMessages(int days) {
        try {
            Date cutoffDate = new Date(System.currentTimeMillis() - days * 24 * 60 * 60 * 1000L);

            LambdaQueryWrapper<UnifiedMessage> query = new LambdaQueryWrapper<>();
            query.eq(UnifiedMessage::getStatus, 2)
                 .lt(UnifiedMessage::getUpdateTime, cutoffDate);

            List<UnifiedMessage> deletedMessages = this.list(query);
            if (!deletedMessages.isEmpty()) {
                List<Long> deletedIds = deletedMessages.stream()
                        .map(UnifiedMessage::getId)
                        .collect(Collectors.toList());

                boolean removed = this.removeByIds(deletedIds);
                if (removed) {
                    log.info("清理已删除消息成功: 数量={}", deletedIds.size());
                    return deletedIds.size();
                }
            }

        } catch (Exception e) {
            log.error("清理已删除消息失败", e);
        }

        return 0;
    }

    /**
     * 转换为VO对象
     */
    private UnifiedMessageVO convertToVO(UnifiedMessage message) {
        UnifiedMessageVO vo = new UnifiedMessageVO();
        BeanUtils.copyProperties(message, vo);

        // 设置发送者信息
        if (message.getSenderId() != null) {
            try {
                User sender = userService.getById(message.getSenderId());
                if (sender != null) {
                    vo.setSenderName(sender.getUserName());
                    vo.setSenderAvatar(sender.getUserAvatar());
                }
            } catch (Exception e) {
                log.warn("获取发送者信息失败: senderId={}", message.getSenderId(), e);
            }
        }

        return vo;
    }

    /**
     * 发布推送事件
     */
    private void publishPushEvent(MessagePushEvent.PushType pushType, Long targetId, UnifiedMessage message) {
        try {
            MessagePushEvent pushEvent;
            if (pushType == MessagePushEvent.PushType.TO_CONTEST) {
                pushEvent = new MessagePushEvent(pushType, targetId, message);
            } else {
                pushEvent = new MessagePushEvent(pushType, targetId, message);
            }
            eventPublisher.publishEvent(pushEvent);
        } catch (Exception e) {
            log.warn("发布推送事件失败: pushType={}, targetId={}", pushType, targetId, e);
        }
    }
}
