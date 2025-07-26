package com.sjdddd.sojbackend.model.vo;

import com.sjdddd.sojbackend.model.enums.MessageCategory;
import com.sjdddd.sojbackend.model.enums.MessageType;
import lombok.Data;

import java.util.Date;

/**
 * 统一消息VO
 */
@Data
public class UnifiedMessageVO {
    
    /**
     * 主键ID
     */
    private Long id;
    
    /**
     * 消息类型
     */
    private String messageType;
    
    /**
     * 消息分类
     */
    private String category;
    
    /**
     * 消息优先级
     */
    private Integer priority;
    
    /**
     * 发送者ID
     */
    private Long senderId;
    
    /**
     * 发送者姓名
     */
    private String senderName;
    
    /**
     * 发送者头像
     */
    private String senderAvatar;
    
    /**
     * 接收者ID
     */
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
     * 来源类型
     */
    private String sourceType;
    
    /**
     * 来源ID
     */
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
     * 是否需要实时推送
     */
    private Integer isRealtime;
    
    /**
     * 聚合数量
     */
    private Integer aggregateCount;
    
    /**
     * 创建时间
     */
    private Date createTime;
    
    /**
     * 阅读时间
     */
    private Date readTime;
    
    /**
     * 过期时间
     */
    private Date expireTime;
    
    /**
     * 更新时间
     */
    private Date updateTime;
    
    // ========== 辅助方法 ==========
    
    /**
     * 获取消息类型枚举
     */
    public MessageType getMessageTypeEnum() {
        return MessageType.fromCode(this.messageType);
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
     * 是否为聚合消息
     */
    public boolean isAggregated() {
        return aggregateCount != null && aggregateCount > 1;
    }
    
    /**
     * 获取优先级描述
     */
    public String getPriorityDesc() {
        if (priority == null) return "普通";
        switch (priority) {
            case 1: return "低";
            case 2: return "中";
            case 3: return "高";
            case 4: return "紧急";
            default: return "普通";
        }
    }
    
    /**
     * 获取状态描述
     */
    public String getStatusDesc() {
        if (status == null) return "未知";
        switch (status) {
            case 0: return "未读";
            case 1: return "已读";
            case 2: return "已删除";
            default: return "未知";
        }
    }
}
