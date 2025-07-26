package com.sjdddd.sojbackend.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.sjdddd.sojbackend.model.enums.MessageCategory;
import com.sjdddd.sojbackend.model.enums.MessageType;
import lombok.Data;

import java.util.Date;

/**
 * 统一消息表
 * @TableName unified_message
 */
@TableName(value = "unified_message")
@Data
public class UnifiedMessage {
    
    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    
    /**
     * 消息类型
     */
    @TableField("message_type")
    private String messageType;

    /**
     * 消息分类
     */
    private String category;

    /**
     * 消息优先级 1:低 2:中 3:高 4:紧急
     */
    private Integer priority;

    /**
     * 发送者ID（系统消息为null）
     */
    @TableField("sender_id")
    private Long senderId;

    /**
     * 接收者ID
     */
    @TableField("recipient_id")
    private Long recipientId;
    
    /**
     * 消息标题
     */
    private String title;
    
    /**
     * 消息内容
     */
    private String content;
    
    /**
     * 消息模板ID
     */
    @TableField("template_id")
    private Long templateId;

    /**
     * 模板数据（JSON格式）
     */
    @TableField("template_data")
    private String templateData;

    /**
     * 来源类型（POST、COMMENT、CONTEST、SYSTEM等）
     */
    @TableField("source_type")
    private String sourceType;

    /**
     * 来源ID
     */
    @TableField("source_id")
    private Long sourceId;

    /**
     * 跳转链接
     */
    private String url;

    /**
     * 消息状态 0:未读 1:已读 2:删除
     */
    private Integer status;

    /**
     * 是否需要实时推送 0:否 1:是
     */
    @TableField("is_realtime")
    private Integer isRealtime;

    /**
     * 消息聚合键（用于聚合相似消息）
     */
    @TableField("aggregate_key")
    private String aggregateKey;
    
    /**
     * 聚合数量
     */
    @TableField("aggregate_count")
    private Integer aggregateCount;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private Date createTime;

    /**
     * 阅读时间
     */
    @TableField("read_time")
    private Date readTime;

    /**
     * 过期时间
     */
    @TableField("expire_time")
    private Date expireTime;

    /**
     * 更新时间
     */
    @TableField("update_time")
    private Date updateTime;

    /**
     * 是否删除 0-否 1-是
     */
    @TableLogic
    @TableField("is_delete")
    private Integer isDelete;
    
    // ========== 辅助方法 ==========
    
    /**
     * 获取消息类型枚举
     */
    public MessageType getMessageTypeEnum() {
        return MessageType.fromCode(this.messageType);
    }
    
    /**
     * 设置消息类型枚举
     */
    public void setMessageTypeEnum(MessageType messageType) {
        this.messageType = messageType.getCode();
        this.category = messageType.getCategory().getCode();
        this.priority = messageType.getPriority();
        this.isRealtime = messageType.isRealtime() ? 1 : 0;
    }
    
    /**
     * 获取消息分类枚举
     */
    public MessageCategory getCategoryEnum() {
        return MessageCategory.fromCode(this.category);
    }
    
    /**
     * 是否未读
     */
    public boolean isUnread() {
        return status != null && status == 0;
    }
    
    /**
     * 是否已读
     */
    public boolean isRead() {
        return status != null && status == 1;
    }
    
    /**
     * 是否已删除
     */
    public boolean isDeleted() {
        return status != null && status == 2;
    }
    
    /**
     * 是否已过期
     */
    public boolean isExpired() {
        return expireTime != null && expireTime.before(new Date());
    }
    
    /**
     * 标记为已读
     */
    public void markAsRead() {
        this.status = 1;
        this.readTime = new Date();
    }
    
    /**
     * 标记为删除
     */
    public void markAsDeleted() {
        this.status = 2;
    }
}
