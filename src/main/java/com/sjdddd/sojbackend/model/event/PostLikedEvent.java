package com.sjdddd.sojbackend.model.event;

import com.sjdddd.sojbackend.model.enums.MessageType;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 帖子点赞事件
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PostLikedEvent extends MessageEvent {
    
    public PostLikedEvent(Long senderId, Long recipientId, Long postId, String postTitle) {
        super(MessageType.LIKE_POST, senderId, recipientId);
        setSourceType("POST");
        setSourceId(postId);
        addData("postId", postId);
        addData("postTitle", postTitle);
    }
    
    @Override
    public String generateAggregateKey() {
        // 聚合键：消息类型_接收者_帖子ID
        return String.format("%s_%d_%d", getMessageType().getCode(), getRecipientId(), getSourceId());
    }
    
    @Override
    public String generateUrl() {
        return "/post/" + getSourceId();
    }
    
    public Long getPostId() {
        return getLongData("postId");
    }
    
    public String getPostTitle() {
        return getStringData("postTitle");
    }
}
