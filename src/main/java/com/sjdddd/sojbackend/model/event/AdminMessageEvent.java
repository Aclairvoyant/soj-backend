package com.sjdddd.sojbackend.model.event;

import com.sjdddd.sojbackend.model.enums.MessageType;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理员消息事件
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminMessageEvent extends MessageEvent {

    /**
     * 消息标题
     */
    private String title;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 消息优先级
     */
    private String priority;

    /**
     * 是否为广播消息
     */
    private boolean broadcast;

    /**
     * 额外数据（JSON字符串）
     */
    private String extraData;

    /**
     * 消息分类
     */
    private String category;

    public AdminMessageEvent() {
        super();
    }

    public AdminMessageEvent(MessageType messageType, Long senderId, Long recipientId) {
        super(messageType, senderId, recipientId);
        this.priority = "medium";
    }

    @Override
    public String generateAggregateKey() {
        if (broadcast) {
            // 广播消息按类型和标题聚合
            return String.format("broadcast_%s_%s", getMessageType(), title);
        } else {
            // 私信按发送者和接收者聚合
            return String.format("private_%d_%d_%s", getSenderId(), getRecipientId(), getMessageType());
        }
    }

    @Override
    public String generateUrl() {
        // 根据消息类型生成跳转URL
        switch (getMessageType()) {
            case SYSTEM_NOTICE:
                return "/notices/system";
            case ADMIN_ANNOUNCEMENT:
                return "/notices/announcements";
            case EMERGENCY_NOTICE:
                return "/notices/emergency";
            case PRIVATE_MESSAGE:
                return "/messages/private";
            default:
                return "/messages";
        }
    }

    /**
     * 创建广播消息事件
     */
    public static AdminMessageEvent createBroadcast(MessageType messageType, Long senderId, 
                                                   String title, String content) {
        AdminMessageEvent event = new AdminMessageEvent(messageType, senderId, null);
        event.setTitle(title);
        event.setContent(content);
        event.setBroadcast(true);
        event.setPriority("medium");
        
        // 将标题和内容添加到数据映射中，供模板处理使用
        event.addData("title", title);
        event.addData("content", content);
        
        return event;
    }

    /**
     * 创建私信事件
     */
    public static AdminMessageEvent createPrivate(MessageType messageType, Long senderId, 
                                                 Long recipientId, String title, String content) {
        AdminMessageEvent event = new AdminMessageEvent(messageType, senderId, recipientId);
        event.setTitle(title);
        event.setContent(content);
        event.setBroadcast(false);
        event.setPriority("medium");
        
        // 将标题和内容添加到数据映射中，供模板处理使用
        event.addData("title", title);
        event.addData("content", content);
        
        return event;
    }
}