package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestRegistration;
import com.sjdddd.sojbackend.model.entity.UnifiedMessage;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.enums.MessageType;
import com.sjdddd.sojbackend.model.event.MessageEvent;
import com.sjdddd.sojbackend.service.*;
import com.sjdddd.sojbackend.websocket.ContestWebSocketHandler;
import com.sjdddd.sojbackend.websocket.GeneralWebSocketHandler;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 实时推送服务实现
 */
@Service
@Slf4j
public class RealTimePushServiceImpl implements RealTimePushService {

    @Resource
    private ContestService contestService;

    @Resource
    private ContestRegistrationService contestRegistrationService;

    @Resource
    private UserService userService;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private ObjectMapper objectMapper;

    @Resource
    private ApplicationEventPublisher eventPublisher;

    private static final String ONLINE_USERS_KEY = "push:online:users";
    private static final String USER_PUSH_SETTINGS_KEY = "push:settings:";
    private static final String OFFLINE_MESSAGES_KEY = "push:offline:";

    // ========== 基础推送功能 ==========

    @Override
    public void pushToUser(Long userId, UnifiedMessage message) {
        try {
            // 检查用户推送设置
            if (!isUserAllowPush(userId, message.getMessageTypeEnum())) {
                log.debug("用户禁用了此类型消息推送: userId={}, messageType={}",
                        userId, message.getMessageType());
                return;
            }

            // 检查用户是否在线
            if (isUserOnline(userId)) {
                // 在线推送
                pushMessageToWebSocket(userId, message);
            } else {
                // 离线消息处理
                handleOfflineMessage(userId, message);
            }

        } catch (Exception e) {
            log.error("推送消息给用户失败: userId={}, messageId={}", userId, message.getId(), e);
        }
    }

    @Override
    public void pushToUsers(List<Long> userIds, UnifiedMessage message) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }

        for (Long userId : userIds) {
            pushToUser(userId, message);
        }
    }

    @Override
    public void pushToContest(Long contestId, UnifiedMessage message) {
        try {
            List<Long> contestUsers = getContestOnlineUsers(contestId);
            if (!contestUsers.isEmpty()) {
                // 使用WebSocket广播给比赛参与者
                Map<String, Object> pushData = createPushData(message);
                ContestWebSocketHandler.pushContestNotification(contestId, pushData);

                log.info("推送比赛消息成功: contestId={}, 在线用户数={}", contestId, contestUsers.size());
            }

        } catch (Exception e) {
            log.error("推送比赛消息失败: contestId={}, messageId={}", contestId, message.getId(), e);
        }
    }

    @Override
    public void pushToAllOnlineUsers(UnifiedMessage message) {
        try {
            List<Long> onlineUsers = getOnlineUsers();
            if (!onlineUsers.isEmpty()) {
                pushToUsers(onlineUsers, message);
                log.info("系统广播消息成功: 在线用户数={}", onlineUsers.size());
            }

        } catch (Exception e) {
            log.error("系统广播消息失败: messageId={}", message.getId(), e);
        }
    }

    // ========== 管理员紧急通知功能 ==========

    @Override
    public boolean sendContestEmergencyNotice(Long adminId, Long contestId, String title, String content, Integer priority) {
        try {
            // 验证管理员权限
            if (!validateAdminPermission(adminId)) {
                log.warn("非管理员尝试发送紧急通知: adminId={}", adminId);
                return false;
            }

            // 获取比赛信息
            Contest contest = contestService.getById(contestId);
            if (contest == null) {
                log.error("比赛不存在: contestId={}", contestId);
                return false;
            }

            // 创建紧急通知消息
            UnifiedMessage emergencyMessage = new UnifiedMessage();
            emergencyMessage.setMessageTypeEnum(MessageType.SYSTEM_ANNOUNCEMENT);
            emergencyMessage.setSenderId(adminId);
            emergencyMessage.setTitle(title);
            emergencyMessage.setContent(content);
            emergencyMessage.setPriority(priority != null ? priority : 4); // 默认紧急
            emergencyMessage.setSourceType("CONTEST");
            emergencyMessage.setSourceId(contestId);
            emergencyMessage.setUrl("/contest/" + contestId);
            emergencyMessage.setIsRealtime(1);
            emergencyMessage.setStatus(0);
            emergencyMessage.setCreateTime(new Date());

            // 获取比赛参与者
            List<Long> participants = getContestParticipants(contestId);

            // 为每个参与者发布消息事件
            for (Long userId : participants) {
                publishEmergencyMessageEvent(adminId, userId, title, content, contestId, priority);
            }

            // 立即推送给所有参与者（包括离线用户）
            pushEmergencyMessageToUsers(participants, emergencyMessage);

            log.info("发送比赛紧急通知成功: contestId={}, 参与者数={}, title={}",
                    contestId, participants.size(), title);
            return true;

        } catch (Exception e) {
            log.error("发送比赛紧急通知失败: contestId={}", contestId, e);
            return false;
        }
    }

    @Override
    public boolean sendProblemUpdateNotice(Long adminId, Long contestId, Long questionId, String title, String updateContent, Integer priority) {
        // 如果没有提供标题，使用默认标题
        if (StringUtils.isBlank(title)) {
            title = "题目更新通知";
        }
        
        // 如果没有提供优先级，使用默认优先级
        if (priority == null) {
            priority = 4;
        }
        
        String content = StringUtils.isNotBlank(updateContent) ? updateContent : 
                String.format("题目 %s 已更新", getQuestionTitle(questionId));

        return sendContestEmergencyNotice(adminId, contestId, title, content, priority);
    }

    @Override
    public boolean sendContestPauseNotice(Long adminId, Long contestId, String reason) {
        String title = "比赛暂停通知";
        String content = String.format("比赛已暂停。原因：%s", reason);

        return sendContestEmergencyNotice(adminId, contestId, title, content, 4);
    }

    @Override
    public boolean sendContestResumeNotice(Long adminId, Long contestId) {
        String title = "比赛恢复通知";
        String content = "比赛已恢复正常进行，请继续答题。";

        return sendContestEmergencyNotice(adminId, contestId, title, content, 3);
    }

    @Override
    public boolean sendContestExtensionNotice(Long adminId, Long contestId, Date newEndTime, String reason) {
        String title = "比赛延期通知";
        String content = String.format("比赛结束时间已延长至 %s。原因：%s",
                formatDateTime(newEndTime), reason);

        return sendContestEmergencyNotice(adminId, contestId, title, content, 3);
    }

    @Override
    public boolean sendMaintenanceNotice(Long adminId, String title, String content, Date startTime, Date endTime) {
        try {
            // 验证管理员权限
            if (!validateAdminPermission(adminId)) {
                return false;
            }

            // 创建维护通知
            UnifiedMessage maintenanceMessage = new UnifiedMessage();
            maintenanceMessage.setMessageTypeEnum(MessageType.MAINTENANCE_NOTICE);
            maintenanceMessage.setSenderId(adminId);
            maintenanceMessage.setTitle(title);
            maintenanceMessage.setContent(content);
            maintenanceMessage.setPriority(4); // 紧急
            maintenanceMessage.setSourceType("SYSTEM");
            maintenanceMessage.setIsRealtime(1);
            maintenanceMessage.setStatus(0);
            maintenanceMessage.setCreateTime(new Date());

            // 推送给所有在线用户
            pushToAllOnlineUsers(maintenanceMessage);

            log.info("发送系统维护通知成功: title={}", title);
            return true;

        } catch (Exception e) {
            log.error("发送系统维护通知失败", e);
            return false;
        }
    }

    // ========== 连接管理 ==========

    @Override
    public boolean isUserOnline(Long userId) {
        try {
            // 优先检查通用WebSocket连接状态
            boolean generalWsOnline = GeneralWebSocketHandler.isUserOnline(userId);
            if (generalWsOnline) {
                return true;
            }

            // 检查比赛WebSocket连接状态
            boolean contestWsOnline = ContestWebSocketHandler.isUserOnline(userId);
            if (contestWsOnline) {
                return true;
            }

            // 备用检查Redis状态
            return Boolean.TRUE.equals(redisTemplate.opsForSet().isMember(ONLINE_USERS_KEY, userId.toString()));
        } catch (Exception e) {
            log.warn("检查用户在线状态失败: userId={}", userId, e);
            return false;
        }
    }

    @Override
    public List<Long> getOnlineUsers() {
        try {
            Set<Long> allOnlineUsers = new HashSet<>();

            // 从通用WebSocket获取在线用户
            Set<Long> generalWsUsers = GeneralWebSocketHandler.getOnlineUsers();
            allOnlineUsers.addAll(generalWsUsers);

            // 从比赛WebSocket获取在线用户
            Set<Long> contestWsUsers = ContestWebSocketHandler.getOnlineUsers();
            allOnlineUsers.addAll(contestWsUsers);

            if (!allOnlineUsers.isEmpty()) {
                return new ArrayList<>(allOnlineUsers);
            }

            // 备用从Redis获取
            Set<Object> onlineUserIds = redisTemplate.opsForSet().members(ONLINE_USERS_KEY);
            if (onlineUserIds == null) {
                return new ArrayList<>();
            }

            return onlineUserIds.stream()
                    .map(id -> Long.parseLong(id.toString()))
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("获取在线用户列表失败", e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<Long> getContestOnlineUsers(Long contestId) {
        try {
            // 获取比赛参与者
            List<Long> participants = getContestParticipants(contestId);

            // 过滤在线用户
            return participants.stream()
                    .filter(this::isUserOnline)
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("获取比赛在线用户失败: contestId={}", contestId, e);
            return new ArrayList<>();
        }
    }

    @Override
    public Map<String, Object> getConnectionStats() {
        Map<String, Object> stats = new HashMap<>();

        try {
            List<Long> onlineUsers = getOnlineUsers();
            stats.put("totalOnlineUsers", onlineUsers.size());
            stats.put("timestamp", new Date());

            // 获取WebSocket连接统计
            Map<String, Object> wsStats = ContestWebSocketHandler.getConnectionStats();
            stats.putAll(wsStats);

        } catch (Exception e) {
            log.error("获取连接统计失败", e);
        }

        return stats;
    }

    @Override
    public void disconnectUser(Long userId) {
        try {
            // 从在线用户集合中移除
            redisTemplate.opsForSet().remove(ONLINE_USERS_KEY, userId.toString());

            // 关闭WebSocket连接（如果存在）
            // 这里需要根据具体的WebSocket实现来处理

            log.info("强制断开用户连接: userId={}", userId);

        } catch (Exception e) {
            log.error("强制断开用户连接失败: userId={}", userId, e);
        }
    }

    @Override
    public void closeContestConnections(Long contestId) {
        try {
            ContestWebSocketHandler.closeContestConnections(contestId);
            log.info("关闭比赛连接成功: contestId={}", contestId);

        } catch (Exception e) {
            log.error("关闭比赛连接失败: contestId={}", contestId, e);
        }
    }

    // ========== 辅助方法 ==========

    /**
     * 推送消息到WebSocket
     */
    private void pushMessageToWebSocket(Long userId, UnifiedMessage message) {
        try {
            Map<String, Object> pushData = createPushData(message);
            String jsonData = objectMapper.writeValueAsString(pushData);

            // 根据消息类型选择推送方式
            if (message.getSourceType() != null && "CONTEST".equals(message.getSourceType())) {
                // 比赛相关消息推送到比赛WebSocket
                ContestWebSocketHandler.sendToUser(message.getSourceId(), userId, jsonData);
            } else {
                // 普通消息推送到通用WebSocket
                GeneralWebSocketHandler.sendToUser(userId, jsonData);
            }

        } catch (Exception e) {
            log.error("WebSocket推送失败: userId={}, messageId={}", userId, message.getId(), e);
        }
    }

    /**
     * 创建推送数据
     */
    private Map<String, Object> createPushData(UnifiedMessage message) {
        Map<String, Object> data = new HashMap<>();
        data.put("type", "message");
        data.put("messageId", message.getId());
        data.put("messageType", message.getMessageType());
        data.put("category", message.getCategory());
        data.put("priority", message.getPriority());
        data.put("title", message.getTitle());
        data.put("content", message.getContent());
        data.put("url", message.getUrl());
        data.put("createTime", message.getCreateTime());
        data.put("isRealtime", message.getIsRealtime());
        return data;
    }

    /**
     * 验证管理员权限
     */
    private boolean validateAdminPermission(Long adminId) {
        try {
            User admin = userService.getById(adminId);
            return admin != null && "admin".equals(admin.getUserRole());
        } catch (Exception e) {
            log.error("验证管理员权限失败: adminId={}", adminId, e);
            return false;
        }
    }

    /**
     * 获取比赛参与者
     */
    private List<Long> getContestParticipants(Long contestId) {
        try {
            LambdaQueryWrapper<ContestRegistration> query = new LambdaQueryWrapper<>();
            query.eq(ContestRegistration::getContestId, contestId)
                 .eq(ContestRegistration::getIsDelete, 0);

            return contestRegistrationService.list(query).stream()
                    .map(ContestRegistration::getUserId)
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("获取比赛参与者失败: contestId={}", contestId, e);
            return new ArrayList<>();
        }
    }

    /**
     * 获取题目标题
     */
    private String getQuestionTitle(Long questionId) {
        // 这里需要根据实际的Question服务来实现
        return "题目" + questionId;
    }

    /**
     * 格式化日期时间
     */
    private String formatDateTime(Date date) {
        if (date == null) return "";
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(date);
    }

    // ========== 离线消息处理 ==========

    @Override
    public void handleOfflineMessage(Long userId, UnifiedMessage message) {
        try {
            // 只处理高优先级消息的离线存储
            if (message.getPriority() >= 3) {
                String key = OFFLINE_MESSAGES_KEY + userId;
                // 将UnifiedMessage序列化为JSON字符串
                String messageJson = objectMapper.writeValueAsString(message);
                redisTemplate.opsForList().leftPush(key, messageJson);
                redisTemplate.expire(key, 7, TimeUnit.DAYS);

                // 限制离线消息数量
                redisTemplate.opsForList().trim(key, 0, 99); // 最多保存100条
            }

        } catch (Exception e) {
            log.error("处理离线消息失败: userId={}, messageId={}", userId, message.getId(), e);
        }
    }

    @Override
    public List<UnifiedMessage> getOfflineMessages(Long userId, Date lastOnlineTime) {
        try {
            String key = OFFLINE_MESSAGES_KEY + userId;
            List<Object> messages = redisTemplate.opsForList().range(key, 0, -1);

            if (messages == null) {
                return new ArrayList<>();
            }

            return messages.stream()
                    .filter(Objects::nonNull)
                    .map(obj -> {
                        try {
                            // 将JSON字符串反序列化为UnifiedMessage对象
                            return objectMapper.readValue(obj.toString(), UnifiedMessage.class);
                        } catch (Exception e) {
                            log.warn("反序列化离线消息失败: {}", obj, e);
                            return null;
                        }
                    })
                    .filter(Objects::nonNull)
                    .filter(msg -> msg.getCreateTime().after(lastOnlineTime))
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("获取离线消息失败: userId={}", userId, e);
            return new ArrayList<>();
        }
    }

    @Override
    public void pushOfflineMessageSummary(Long userId) {
        try {
            List<UnifiedMessage> offlineMessages = getOfflineMessages(userId,
                    new Date(System.currentTimeMillis() - 24 * 60 * 60 * 1000)); // 24小时内

            if (!offlineMessages.isEmpty()) {
                // 创建离线消息摘要
                UnifiedMessage summary = new UnifiedMessage();
                summary.setMessageTypeEnum(MessageType.SYSTEM_ANNOUNCEMENT);
                summary.setRecipientId(userId);
                summary.setTitle("离线消息摘要");
                summary.setContent(String.format("您有 %d 条未读消息", offlineMessages.size()));
                summary.setUrl("/messages");
                summary.setPriority(2);
                summary.setIsRealtime(1);
                summary.setCreateTime(new Date());

                pushToUser(userId, summary);
            }

        } catch (Exception e) {
            log.error("推送离线消息摘要失败: userId={}", userId, e);
        }
    }

    // ========== 消息优先级处理 ==========

    @Override
    public void pushHighPriorityMessage(Long userId, UnifiedMessage message) {
        try {
            // 高优先级消息忽略用户设置，强制推送
            if (isUserOnline(userId)) {
                pushMessageToWebSocket(userId, message);
            } else {
                handleOfflineMessage(userId, message);
            }

        } catch (Exception e) {
            log.error("推送高优先级消息失败: userId={}, messageId={}", userId, message.getId(), e);
        }
    }

    @Override
    public void pushEmergencyMessage(Long userId, UnifiedMessage message) {
        try {
            // 紧急消息：立即推送，忽略所有设置
            message.setPriority(4); // 设置为紧急优先级

            if (isUserOnline(userId)) {
                pushMessageToWebSocket(userId, message);

                // 紧急消息可能需要额外的推送方式（如短信、邮件等）
                // 这里可以扩展其他推送渠道

            } else {
                handleOfflineMessage(userId, message);
            }

            log.info("推送紧急消息: userId={}, messageId={}", userId, message.getId());

        } catch (Exception e) {
            log.error("推送紧急消息失败: userId={}, messageId={}", userId, message.getId(), e);
        }
    }

    @Override
    public void pushEmergencyMessageToUsers(List<Long> userIds, UnifiedMessage message) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }

        for (Long userId : userIds) {
            pushEmergencyMessage(userId, message);
        }
    }

    // ========== 推送设置 ==========

    @Override
    public boolean updateUserPushSettings(Long userId, Map<String, Object> settings) {
        try {
            String key = USER_PUSH_SETTINGS_KEY + userId;
            
            // 将所有值转换为String类型，解决Redis序列化问题
            Map<String, String> stringSettings = new HashMap<>();
            for (Map.Entry<String, Object> entry : settings.entrySet()) {
                String value = entry.getValue() != null ? entry.getValue().toString() : "";
                stringSettings.put(entry.getKey(), value);
            }
            
            redisTemplate.opsForHash().putAll(key, stringSettings);
            redisTemplate.expire(key, 30, TimeUnit.DAYS);

            log.info("更新用户推送设置成功: userId={}", userId);
            return true;

        } catch (Exception e) {
            log.error("更新用户推送设置失败: userId={}", userId, e);
            return false;
        }
    }

    @Override
    public Map<String, Object> getUserPushSettings(Long userId) {
        try {
            String key = USER_PUSH_SETTINGS_KEY + userId;
            Map<Object, Object> settings = redisTemplate.opsForHash().entries(key);

            Map<String, Object> result = new HashMap<>();
            for (Map.Entry<Object, Object> entry : settings.entrySet()) {
                result.put(entry.getKey().toString(), entry.getValue());
            }

            // 设置默认值
            if (result.isEmpty()) {
                result.put("enablePush", true);
                result.put("enableSound", true);
                result.put("enableVibration", true);
                result.put("quietHours", false);
                result.put("quietStart", "22:00");
                result.put("quietEnd", "08:00");
            }

            return result;

        } catch (Exception e) {
            log.error("获取用户推送设置失败: userId={}", userId, e);
            return new HashMap<>();
        }
    }

    @Override
    public boolean isUserAllowPush(Long userId, MessageType messageType) {
        try {
            Map<String, Object> settings = getUserPushSettings(userId);

            // 检查总开关 - 处理String转Boolean
            Object enablePushObj = settings.get("enablePush");
            if (enablePushObj != null) {
                boolean enablePush;
                if (enablePushObj instanceof Boolean) {
                    enablePush = (Boolean) enablePushObj;
                } else {
                    // 从Redis获取的是String，需要转换
                    enablePush = Boolean.parseBoolean(enablePushObj.toString());
                }
                if (!enablePush) {
                    return false;
                }
            }

            // 紧急消息和系统通知总是推送
            if (messageType.getPriority() >= 4 ||
                messageType.getCategory().getCode().equals("SYSTEM")) {
                return true;
            }

            // 检查分类设置
            String categoryKey = "enable" + messageType.getCategory().getCode();
            Object enableCategoryObj = settings.get(categoryKey);
            if (enableCategoryObj != null) {
                boolean enableCategory;
                if (enableCategoryObj instanceof Boolean) {
                    enableCategory = (Boolean) enableCategoryObj;
                } else {
                    enableCategory = Boolean.parseBoolean(enableCategoryObj.toString());
                }
                if (!enableCategory) {
                    return false;
                }
            }

            // 检查免打扰时间
            Object quietHoursObj = settings.get("quietHours");
            if (quietHoursObj != null) {
                boolean quietHours;
                if (quietHoursObj instanceof Boolean) {
                    quietHours = (Boolean) quietHoursObj;
                } else {
                    quietHours = Boolean.parseBoolean(quietHoursObj.toString());
                }
                if (quietHours && isInQuietHours(settings)) {
                    return false;
                }
            }

            return true;

        } catch (Exception e) {
            log.error("检查用户推送权限失败: userId={}, messageType={}", userId, messageType, e);
            return true; // 默认允许推送
        }
    }

    /**
     * 检查是否在免打扰时间内
     */
    private boolean isInQuietHours(Map<String, Object> settings) {
        try {
            String quietStart = (String) settings.get("quietStart");
            String quietEnd = (String) settings.get("quietEnd");

            if (quietStart == null || quietEnd == null) {
                return false;
            }

            // 简单的时间检查（这里可以根据需要实现更复杂的逻辑）
            Calendar now = Calendar.getInstance();
            int currentHour = now.get(Calendar.HOUR_OF_DAY);
            int currentMinute = now.get(Calendar.MINUTE);
            int currentTime = currentHour * 60 + currentMinute;

            String[] startParts = quietStart.split(":");
            String[] endParts = quietEnd.split(":");

            int startTime = Integer.parseInt(startParts[0]) * 60 + Integer.parseInt(startParts[1]);
            int endTime = Integer.parseInt(endParts[0]) * 60 + Integer.parseInt(endParts[1]);

            if (startTime <= endTime) {
                return currentTime >= startTime && currentTime <= endTime;
            } else {
                // 跨天的情况
                return currentTime >= startTime || currentTime <= endTime;
            }

        } catch (Exception e) {
            log.warn("检查免打扰时间失败", e);
            return false;
        }
    }

    /**
     * 发布紧急消息事件
     */
    private void publishEmergencyMessageEvent(Long senderId, Long recipientId, String title, String content, Long contestId, Integer priority) {
        try {
            MessageEvent event = new MessageEvent(MessageType.SYSTEM_ANNOUNCEMENT, senderId, recipientId) {
                @Override
                public String generateAggregateKey() {
                    return null; // 紧急消息不聚合
                }

                @Override
                public String generateUrl() {
                    return "/contest/" + contestId;
                }
            };

            event.setSourceType("CONTEST");
            event.setSourceId(contestId);
            event.addData("title", title);
            event.addData("content", content);
            event.addData("priority", priority);
            event.addData("contestId", contestId);

            eventPublisher.publishEvent(event);

        } catch (Exception e) {
            log.error("发布紧急消息事件失败: senderId={}, recipientId={}", senderId, recipientId, e);
        }
    }
}
