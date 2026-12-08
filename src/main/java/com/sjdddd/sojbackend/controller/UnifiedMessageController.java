package com.sjdddd.sojbackend.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.model.dto.message.AdminSendMessageRequest;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.entity.ContestRegistration;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.sjdddd.sojbackend.service.ContestRegistrationService;
import com.sjdddd.sojbackend.model.enums.MessageCategory;
import com.sjdddd.sojbackend.model.enums.MessageType;
import com.sjdddd.sojbackend.model.event.AdminMessageEvent;
import com.sjdddd.sojbackend.model.event.MessageEvent;
import com.sjdddd.sojbackend.model.vo.UnifiedMessageVO;
import com.sjdddd.sojbackend.service.RealTimePushService;
import com.sjdddd.sojbackend.service.UnifiedMessageService;
import com.sjdddd.sojbackend.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * 统一消息控制器
 */
@RestController
@RequestMapping("/message")
@Slf4j
public class UnifiedMessageController {

    @Resource
    private UnifiedMessageService unifiedMessageService;

    @Resource
    private ContestRegistrationService contestRegistrationService;

    @Resource
    private RealTimePushService realTimePushService;

    @Resource
    private UserService userService;

    @Resource
    private ObjectMapper objectMapper;

    /**
     * 分页查询用户消息
     */
    @GetMapping("/page")
    public BaseResponse<Page<UnifiedMessageVO>> pageUserMessages(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Integer status,
            HttpServletRequest request) {

        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        MessageCategory messageCategory = null;
        if (category != null) {
            try {
                messageCategory = MessageCategory.fromCode(category);
            } catch (IllegalArgumentException e) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "无效的消息分类");
            }
        }

        Page<UnifiedMessageVO> messagePage = unifiedMessageService.pageUserMessages(
                loginUser.getId(), messageCategory, status, pageNum, pageSize);

        return ResultUtils.success(messagePage);
    }

    /**
     * 获取用户未读消息列表
     */
    @GetMapping("/unread")
    public BaseResponse<List<UnifiedMessageVO>> getUnreadMessages(
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "20") int limit,
            HttpServletRequest request) {

        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        MessageCategory messageCategory = null;
        if (category != null) {
            try {
                messageCategory = MessageCategory.fromCode(category);
            } catch (IllegalArgumentException e) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "无效的消息分类");
            }
        }

        List<UnifiedMessageVO> messages = unifiedMessageService.getUserUnreadMessages(
                loginUser.getId(), messageCategory, limit);

        return ResultUtils.success(messages);
    }

    /**
     * 获取用户未读消息数量
     */
    @GetMapping("/unread/count")
    public BaseResponse<Map<MessageCategory, Long>> getUnreadCount(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        Map<MessageCategory, Long> unreadCount = unifiedMessageService.getUserUnreadCountByCategory(loginUser.getId());
        return ResultUtils.success(unreadCount);
    }

    /**
     * 标记消息为已读
     */
    @PostMapping("/read/{messageId}")
    public BaseResponse<Boolean> markAsRead(@PathVariable Long messageId, HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        ThrowUtils.throwIf(messageId == null, ErrorCode.PARAMS_ERROR, "消息ID不能为空");

        boolean result = unifiedMessageService.markAsRead(messageId, loginUser.getId());
        return ResultUtils.success(result);
    }

    /**
     * 批量标记消息为已读
     */
    @PostMapping("/unread/{messageId}")
    public BaseResponse<Boolean> markAsUnread(@PathVariable Long messageId, HttpServletRequest request) {
        User user = userService.getLoginUser(request);
        return ResultUtils.success(unifiedMessageService.markAsUnread(messageId, user.getId()));
    }

    @PostMapping("/read/batch")
    public BaseResponse<Boolean> markBatchAsRead(@RequestBody List<Long> messageIds, HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        ThrowUtils.throwIf(messageIds == null || messageIds.isEmpty(), ErrorCode.PARAMS_ERROR, "消息ID列表不能为空");

        boolean result = unifiedMessageService.markBatchAsRead(messageIds, loginUser.getId());
        return ResultUtils.success(result);
    }

    /**
     * 标记所有消息为已读
     */
    @PostMapping("/read/all")
    public BaseResponse<Boolean> markAllAsRead(@RequestParam(required = false) String category,
                                              HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        MessageCategory messageCategory = null;
        if (category != null) {
            try {
                messageCategory = MessageCategory.fromCode(category);
            } catch (IllegalArgumentException e) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "无效的消息分类");
            }
        }

        boolean result = unifiedMessageService.markAllAsRead(loginUser.getId(), messageCategory);
        return ResultUtils.success(result);
    }

    /**
     * 删除消息
     */
    @PostMapping("/delete/{messageId}")
    public BaseResponse<Boolean> deleteMessage(@PathVariable Long messageId, HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        ThrowUtils.throwIf(messageId == null, ErrorCode.PARAMS_ERROR, "消息ID不能为空");

        boolean result = unifiedMessageService.deleteMessage(messageId, loginUser.getId());
        return ResultUtils.success(result);
    }

    /**
     * 批量删除消息
     */
    @PostMapping("/delete/batch")
    public BaseResponse<Boolean> batchDeleteMessages(@RequestBody List<Long> messageIds, HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        ThrowUtils.throwIf(messageIds == null || messageIds.isEmpty(), ErrorCode.PARAMS_ERROR, "消息ID列表不能为空");

        boolean result = unifiedMessageService.batchDeleteMessages(messageIds, loginUser.getId());
        return ResultUtils.success(result);
    }

    /**
     * 清空所有消息
     */
    @PostMapping("/clear")
    public BaseResponse<Boolean> clearAllMessages(@RequestParam(required = false) String category,
                                                 HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        MessageCategory messageCategory = null;
        if (category != null) {
            try {
                messageCategory = MessageCategory.fromCode(category);
            } catch (IllegalArgumentException e) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "无效的消息分类");
            }
        }

        boolean result = unifiedMessageService.clearAllMessages(loginUser.getId(), messageCategory);
        return ResultUtils.success(result);
    }

    /**
     * 获取用户推送设置
     */
    @GetMapping("/push/settings")
    public BaseResponse<Map<String, Object>> getPushSettings(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        Map<String, Object> settings = realTimePushService.getUserPushSettings(loginUser.getId());
        return ResultUtils.success(settings);
    }

    /**
     * 更新用户推送设置
     */
    @PostMapping("/push/settings")
    public BaseResponse<Boolean> updatePushSettings(@RequestBody Map<String, Object> settings,
                                                   HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        ThrowUtils.throwIf(settings == null || settings.isEmpty(), ErrorCode.PARAMS_ERROR, "推送设置不能为空");

        boolean result = realTimePushService.updateUserPushSettings(loginUser.getId(), settings);
        return ResultUtils.success(result);
    }

    /**
     * 获取消息统计信息
     */
    @GetMapping("/statistics")
    public BaseResponse<Map<String, Object>> getMessageStatistics(
            @RequestParam(defaultValue = "7") int days,
            HttpServletRequest request) {

        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        Map<String, Object> statistics = unifiedMessageService.getMessageStatistics(loginUser.getId(), days);
        return ResultUtils.success(statistics);
    }

    /**
     * 检查用户是否在线
     */
    @GetMapping("/online/check")
    public BaseResponse<Boolean> checkOnlineStatus(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        boolean isOnline = realTimePushService.isUserOnline(loginUser.getId());
        return ResultUtils.success(isOnline);
    }

    // ========== 管理员接口 ==========

    /**
     * 发送全站消息
     */
    @PostMapping("/admin/broadcast")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> sendBroadcastMessage(@RequestBody @Validated AdminSendMessageRequest request,
                                                     HttpServletRequest httpRequest) {
        String mode = request.getSendMode();
        ThrowUtils.throwIf(!(mode == null || "immediate".equals(mode) || "broadcast".equals(mode))
                        || request.getContestId() != null
                        || (request.getRecipientIds() != null && !request.getRecipientIds().isEmpty()),
                ErrorCode.PARAMS_ERROR, "定向消息不能使用广播接口");
        User loginUser = userService.getLoginUser(httpRequest);
        
        // 参数验证
        ThrowUtils.throwIf(request.getTitle().length() > 100, ErrorCode.PARAMS_ERROR, "消息标题不能超过100字符");
        ThrowUtils.throwIf(request.getContent().length() > 2000, ErrorCode.PARAMS_ERROR, "消息内容不能超过2000字符");
        
        try {
            // 创建消息事件
            AdminMessageEvent messageEvent = AdminMessageEvent.createBroadcast(
                MessageType.valueOf(request.getMessageType().toUpperCase()),
                loginUser.getId(),
                request.getTitle(),
                request.getContent()
            );
            messageEvent.setPriority(request.getPriority());
            messageEvent.setExtraData(request.getExtraData());
            
            // 设置消息来源为管理员广播
            messageEvent.setSourceType("ADMIN_BROADCAST");
            messageEvent.setSourceId(loginUser.getId());
            
            // 发送消息
            boolean result = unifiedMessageService.sendMessage(messageEvent);
            
            if (result) {
                log.info("管理员发送全站消息成功: adminId={}, title={}", loginUser.getId(), request.getTitle());
            }
            
            return ResultUtils.success(result);
            
        } catch (Exception e) {
            log.error("发送全站消息失败: adminId={}, title={}", loginUser.getId(), request.getTitle(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "发送消息失败");
        }
    }

    /**
     * 发送单用户消息
     */
    @PostMapping("/admin/send")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> sendPrivateMessage(@RequestBody @Validated AdminSendMessageRequest request,
                                                   HttpServletRequest httpRequest) {
        ThrowUtils.throwIf("contest".equals(request.getSendMode()) || request.getContestId() != null,
                ErrorCode.PARAMS_ERROR, "比赛消息必须按比赛报名名单发送");
        return deliverToRecipients(request, httpRequest);
    }

    private BaseResponse<Boolean> deliverToRecipients(AdminSendMessageRequest request,
                                                       HttpServletRequest httpRequest) {
        User loginUser = userService.getLoginUser(httpRequest);
        
        // 参数验证
        ThrowUtils.throwIf(request.getRecipientIds() == null || request.getRecipientIds().isEmpty(), 
                          ErrorCode.PARAMS_ERROR, "接收用户ID列表不能为空");
        ThrowUtils.throwIf(request.getTitle().length() > 100, ErrorCode.PARAMS_ERROR, "消息标题不能超过100字符");
        ThrowUtils.throwIf(request.getContent().length() > 2000, ErrorCode.PARAMS_ERROR, "消息内容不能超过2000字符");
        
        try {
            // 批量发送消息
            List<MessageEvent> messageEvents = new java.util.ArrayList<>();
            
            for (Long recipientId : request.getRecipientIds()) {
                AdminMessageEvent messageEvent = AdminMessageEvent.createPrivate(
                    MessageType.valueOf(request.getMessageType().toUpperCase()),
                    loginUser.getId(),
                    recipientId,
                    request.getTitle(),
                    request.getContent()
                );
                messageEvent.setPriority(request.getPriority());
                messageEvent.setExtraData(request.getExtraData());
                messageEvent.setSourceType("contest".equals(request.getSendMode()) ? "ADMIN_CONTEST" : "ADMIN_PRIVATE");
                messageEvent.setSourceId("contest".equals(request.getSendMode()) ? request.getContestId() : loginUser.getId());
                
                messageEvents.add(messageEvent);
            }
            
            boolean result = unifiedMessageService.sendBatchMessages(messageEvents);
            
            if (result) {
                log.info("管理员发送私信成功: adminId={}, recipientCount={}, title={}", 
                        loginUser.getId(), request.getRecipientIds().size(), request.getTitle());
            }
            
            return ResultUtils.success(result);
            
        } catch (Exception e) {
            log.error("发送私信失败: adminId={}, title={}", loginUser.getId(), request.getTitle(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "发送消息失败");
        }
    }

    @PostMapping("/admin/contest")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> sendContestMessage(@RequestBody @Validated AdminSendMessageRequest request,
                                                    HttpServletRequest httpRequest) {
        ThrowUtils.throwIf(request.getContestId() == null || request.getContestId() <= 0,
                ErrorCode.PARAMS_ERROR, "请选择比赛");
        var participants = contestRegistrationService.list(Wrappers.<ContestRegistration>lambdaQuery()
                .select(ContestRegistration::getUserId)
                .eq(ContestRegistration::getContestId, request.getContestId())
                .eq(ContestRegistration::getStatus, ContestConstant.REGISTRATION_STATUS_APPROVED))
                .stream().map(ContestRegistration::getUserId).distinct().toList();
        ThrowUtils.throwIf(participants.isEmpty(), ErrorCode.PARAMS_ERROR, "比赛没有已通过报名的参与者");
        request.setSendMode("contest");
        request.setRecipientIds(participants);
        return deliverToRecipients(request, httpRequest);
    }

    @PostMapping("/admin/batch")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> sendBatchMessage(@RequestBody @Validated AdminSendMessageRequest request,
                                                 HttpServletRequest httpRequest) {
        String mode = request.getSendMode();
        if ("contest".equals(mode)) return sendContestMessage(request, httpRequest);
        if ("specific".equals(mode)) return sendPrivateMessage(request, httpRequest);
        if ("broadcast".equals(mode)) return sendBroadcastMessage(request, httpRequest);
        ThrowUtils.throwIf((mode != null && !"immediate".equals(mode)) || request.getContestId() != null,
                ErrorCode.PARAMS_ERROR, "发送目标不明确");
        return request.getRecipientIds() == null || request.getRecipientIds().isEmpty()
                ? sendBroadcastMessage(request, httpRequest) : sendPrivateMessage(request, httpRequest);
    }

    /**
     * 发送紧急通知
     */
    @PostMapping("/admin/emergency")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> sendEmergencyNotice(@RequestBody Map<String, Object> params,
                                                    HttpServletRequest httpRequest) {
        User loginUser = userService.getLoginUser(httpRequest);
        
        String title = (String) params.get("title");
        String content = (String) params.get("content");
        String noticeType = (String) params.get("noticeType"); // maintenance, contest_emergency, problem_update
        
        ThrowUtils.throwIf(title == null || title.trim().isEmpty(), ErrorCode.PARAMS_ERROR, "通知标题不能为空");
        ThrowUtils.throwIf(content == null || content.trim().isEmpty(), ErrorCode.PARAMS_ERROR, "通知内容不能为空");
        
        try {
            AdminMessageEvent messageEvent = AdminMessageEvent.createBroadcast(
                MessageType.EMERGENCY_NOTICE,
                loginUser.getId(),
                title,
                content
            );
            messageEvent.setExtraData(objectMapper.writeValueAsString(params));
            
            boolean result = unifiedMessageService.sendMessage(messageEvent);
            
            if (result) {
                log.info("管理员发送紧急通知成功: adminId={}, type={}, title={}", 
                        loginUser.getId(), noticeType, title);
            }
            
            return ResultUtils.success(result);
            
        } catch (Exception e) {
            log.error("发送紧急通知失败: adminId={}, title={}", loginUser.getId(), title, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "发送紧急通知失败");
        }
    }

    /**
     * 获取消息发送统计
     */
    @GetMapping("/admin/statistics")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Map<String, Object>> getMessageSendStatistics(
            @RequestParam(defaultValue = "7") int days) {
        
        Map<String, Object> statistics = unifiedMessageService.getSystemMessageStatistics(days);
        return ResultUtils.success(statistics);
    }
}
