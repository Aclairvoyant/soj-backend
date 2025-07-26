package com.sjdddd.sojbackend.model.event;

import com.sjdddd.sojbackend.model.enums.MessageType;
import lombok.Data;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * 消息事件基类
 */
@Data
public abstract class MessageEvent {

    /**
     * 消息类型
     */
    private MessageType messageType;

    /**
     * 发送者ID
     */
    private Long senderId;

    /**
     * 接收者ID
     */
    private Long recipientId;

    /**
     * 来源类型
     */
    private String sourceType;

    /**
     * 来源ID
     */
    private Long sourceId;

    /**
     * 事件数据
     */
    private Map<String, Object> data;

    /**
     * 事件时间戳
     */
    private Date timestamp;

    /**
     * 是否需要实时推送
     */
    private boolean realtime;

    public MessageEvent() {
        this.data = new HashMap<>();
        this.timestamp = new Date();
        this.realtime = true;
    }

    public MessageEvent(MessageType messageType, Long senderId, Long recipientId) {
        this();
        this.messageType = messageType;
        this.senderId = senderId;
        this.recipientId = recipientId;
        this.realtime = messageType.isRealtime();
    }

    /**
     * 添加数据
     */
    public MessageEvent addData(String key, Object value) {
        this.data.put(key, value);
        return this;
    }

    /**
     * 获取数据
     */
    public Object getData(String key) {
        return this.data.get(key);
    }

    /**
     * 获取字符串数据
     */
    public String getStringData(String key) {
        Object value = getData(key);
        return value != null ? value.toString() : null;
    }

    /**
     * 获取长整型数据
     */
    public Long getLongData(String key) {
        Object value = getData(key);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return null;
    }

    /**
     * 获取整型数据
     */
    public Integer getIntegerData(String key) {
        Object value = getData(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return null;
    }

    /**
     * 生成聚合键
     */
    public abstract String generateAggregateKey();

    /**
     * 生成跳转URL
     */
    public abstract String generateUrl();
}
