package com.sjdddd.sojbackend.model.event;

import com.sjdddd.sojbackend.model.entity.UnifiedMessage;
import lombok.Data;

/**
 * 消息推送事件
 */
@Data
public class MessagePushEvent {

    /**
     * 推送类型
     */
    private PushType pushType;

    /**
     * 目标用户ID
     */
    private Long userId;

    /**
     * 比赛ID（比赛推送时使用）
     */
    private Long contestId;

    /**
     * 消息内容
     */
    private UnifiedMessage message;

    public MessagePushEvent(PushType pushType, Long targetId, UnifiedMessage message) {
        this.pushType = pushType;
        this.message = message;

        if (pushType == PushType.TO_CONTEST) {
            this.contestId = targetId;
        } else {
            this.userId = targetId;
        }
    }

    public enum PushType {
        TO_USER,        // 推送给指定用户
        TO_CONTEST,     // 推送给比赛参与者
        TO_ALL_ONLINE   // 推送给所有在线用户
    }
}
