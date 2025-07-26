package com.sjdddd.sojbackend.model.enums;

import lombok.Getter;

/**
 * 消息分类枚举
 */
@Getter
public enum MessageCategory {
    
    INTERACTION("INTERACTION", "用户互动", "用户之间的互动消息"),
    SYSTEM("SYSTEM", "系统通知", "系统发出的通知消息"),
    CONTEST("CONTEST", "比赛相关", "比赛相关的消息"),
    RATING("RATING", "积分相关", "积分和排名相关的消息"),
    JUDGE("JUDGE", "判题相关", "代码判题相关的消息");
    
    private final String code;
    private final String name;
    private final String description;
    
    MessageCategory(String code, String name, String description) {
        this.code = code;
        this.name = name;
        this.description = description;
    }
    
    /**
     * 根据代码获取消息分类
     */
    public static MessageCategory fromCode(String code) {
        for (MessageCategory category : values()) {
            if (category.getCode().equals(code)) {
                return category;
            }
        }
        throw new IllegalArgumentException("Unknown message category code: " + code);
    }
}
