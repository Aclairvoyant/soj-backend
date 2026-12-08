package com.sjdddd.sojbackend.model.enums;

import lombok.Getter;

/**
 * 统一消息类型枚举
 */
@Getter
public enum MessageType {
    
    // ========== 用户互动类消息 ==========
    LIKE_POST("LIKE_POST", "点赞帖子", MessageCategory.INTERACTION, 1),
    COMMENT_POST("COMMENT_POST", "评论帖子", MessageCategory.INTERACTION, 2),
    REPLY_COMMENT("REPLY_COMMENT", "回复评论", MessageCategory.INTERACTION, 2),
    FAVOUR_POST("FAVOUR_POST", "收藏帖子", MessageCategory.INTERACTION, 1),
    FOLLOW_USER("FOLLOW_USER", "关注用户", MessageCategory.INTERACTION, 2),
    MENTION_USER("MENTION_USER", "@提及用户", MessageCategory.INTERACTION, 2),
    
    // ========== 系统通知类消息 ==========
    SYSTEM_ANNOUNCEMENT("SYSTEM_ANNOUNCEMENT", "系统公告", MessageCategory.SYSTEM, 3),
    SYSTEM_NOTICE("SYSTEM_NOTICE", "系统通知", MessageCategory.SYSTEM, 3),
    ADMIN_ANNOUNCEMENT("ADMIN_ANNOUNCEMENT", "管理员公告", MessageCategory.SYSTEM, 3),
    EMERGENCY_NOTICE("EMERGENCY_NOTICE", "紧急通知", MessageCategory.SYSTEM, 4),
    MAINTENANCE_NOTICE("MAINTENANCE_NOTICE", "维护通知", MessageCategory.SYSTEM, 4),
    POLICY_UPDATE("POLICY_UPDATE", "政策更新", MessageCategory.SYSTEM, 2),
    SECURITY_ALERT("SECURITY_ALERT", "安全提醒", MessageCategory.SYSTEM, 4),
    PRIVATE_MESSAGE("PRIVATE_MESSAGE", "私信", MessageCategory.SYSTEM, 2),
    
    // ========== 比赛相关类消息 ==========
    CONTEST_ANNOUNCEMENT("CONTEST_ANNOUNCEMENT", "比赛公告", MessageCategory.CONTEST, 2),
    PROBLEM_UPDATE_NOTICE("PROBLEM_UPDATE_NOTICE", "题目更新通知", MessageCategory.JUDGE, 2),
    CONTEST_REGISTRATION_SUCCESS("CONTEST_REGISTRATION_SUCCESS", "比赛报名成功", MessageCategory.CONTEST, 2),
    CONTEST_START_REMINDER("CONTEST_START_REMINDER", "比赛开始提醒", MessageCategory.CONTEST, 3),
    CONTEST_END_REMINDER("CONTEST_END_REMINDER", "比赛结束提醒", MessageCategory.CONTEST, 3),
    CONTEST_STATUS_CHANGE("CONTEST_STATUS_CHANGE", "比赛状态变化", MessageCategory.CONTEST, 2),
    CONTEST_RANKING_UPDATE("CONTEST_RANKING_UPDATE", "排名更新", MessageCategory.CONTEST, 1),
    CONTEST_RESULT_PUBLISHED("CONTEST_RESULT_PUBLISHED", "比赛结果公布", MessageCategory.CONTEST, 3),
    
    // ========== 积分相关类消息 ==========
    RATING_CHANGE("RATING_CHANGE", "积分变化", MessageCategory.RATING, 3),
    RANK_PROMOTION("RANK_PROMOTION", "排名提升", MessageCategory.RATING, 3),
    ACHIEVEMENT_UNLOCK("ACHIEVEMENT_UNLOCK", "成就解锁", MessageCategory.RATING, 2),
    MILESTONE_REACHED("MILESTONE_REACHED", "里程碑达成", MessageCategory.RATING, 3),
    
    // ========== 判题相关类消息 ==========
    SUBMIT_RESULT("SUBMIT_RESULT", "提交结果", MessageCategory.JUDGE, 1),
    CONTEST_SUBMIT_RESULT("CONTEST_SUBMIT_RESULT", "比赛提交结果", MessageCategory.JUDGE, 2),
    
    // ========== 特殊消息类型 ==========
    CUSTOM_MESSAGE("CUSTOM_MESSAGE", "自定义消息", MessageCategory.SYSTEM, 1);
    
    private final String code;
    private final String description;
    private final MessageCategory category;
    private final Integer priority; // 1:低 2:中 3:高 4:紧急
    
    MessageType(String code, String description, MessageCategory category, Integer priority) {
        this.code = code;
        this.description = description;
        this.category = category;
        this.priority = priority;
    }
    
    /**
     * 根据代码获取消息类型
     */
    public static MessageType fromCode(String code) {
        for (MessageType type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown message type code: " + code);
    }
    
    /**
     * 是否需要实时推送
     */
    public boolean isRealtime() {
        return priority >= 2 || category == MessageCategory.CONTEST || category == MessageCategory.JUDGE;
    }
    
    /**
     * 是否支持消息聚合
     */
    public boolean isAggregatable() {
        return this == LIKE_POST || this == FAVOUR_POST || this == FOLLOW_USER || 
               this == CONTEST_RANKING_UPDATE;
    }
    
    /**
     * 获取聚合时间窗口（分钟）
     */
    public int getAggregateWindow() {
        switch (this) {
            case LIKE_POST:
            case FAVOUR_POST:
                return 30; // 30分钟内的点赞/收藏聚合
            case FOLLOW_USER:
                return 60; // 1小时内的关注聚合
            case CONTEST_RANKING_UPDATE:
                return 5;  // 5分钟内的排名更新聚合
            default:
                return 0;
        }
    }
}
