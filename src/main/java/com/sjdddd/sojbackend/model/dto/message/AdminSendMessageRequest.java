package com.sjdddd.sojbackend.model.dto.message;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 管理员发送消息请求
 */
@Data
public class AdminSendMessageRequest implements Serializable {

    /**
     * 消息类型 (system_notice, admin_announcement, maintenance_notice, etc.)
     */
    @NotBlank(message = "消息类型不能为空")
    private String messageType;

    /**
     * 消息标题
     */
    @NotBlank(message = "消息标题不能为空")
    private String title;

    /**
     * 消息内容
     */
    @NotBlank(message = "消息内容不能为空")
    private String content;

    /**
     * 接收用户ID列表（为空表示全站消息）
     */
    private List<Long> recipientIds;

    private Long contestId;

    /**
     * 消息优先级 (high, medium, low)
     */
    @jakarta.validation.constraints.Pattern(regexp = "(?i)[1-4]|low|medium|high|urgent", message = "优先级必须为 1 至 4")
    private String priority;

    /**
     * 是否需要推送通知
     */
    private Boolean pushNotification = true;

    /**
     * 消息过期时间（天数）
     */
    private Integer expireDays;

    /**
     * 额外数据（JSON格式）
     */
    private String extraData;

    /**
     * 发送方式 (immediate, scheduled)
     */
    private String sendMode = "immediate";

    /**
     * 预定发送时间（当sendMode为scheduled时必填）
     */
    private Long scheduledTime;

    private static final long serialVersionUID = 1L;
}
