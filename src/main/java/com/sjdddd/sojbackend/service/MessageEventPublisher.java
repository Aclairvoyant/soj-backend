package com.sjdddd.sojbackend.service;

import com.sjdddd.sojbackend.model.enums.MessageType;
import com.sjdddd.sojbackend.model.event.MessageEvent;

/**
 * 消息事件发布器
 * 用于替换原有的直接消息发送逻辑
 */
public interface MessageEventPublisher {
    
    /**
     * 发布消息事件
     */
    void publishEvent(MessageEvent event);
    
    /**
     * 发布帖子点赞事件
     */
    void publishPostLikedEvent(Long senderId, Long recipientId, Long postId, String postTitle);
    
    /**
     * 发布帖子评论事件
     */
    void publishPostCommentEvent(Long senderId, Long recipientId, Long postId, String postTitle, String commentContent);
    
    /**
     * 发布评论回复事件
     */
    void publishCommentReplyEvent(Long senderId, Long recipientId, Long postId, Long commentId, String replyContent);
    
    /**
     * 发布帖子收藏事件
     */
    void publishPostFavourEvent(Long senderId, Long recipientId, Long postId, String postTitle);
    
    /**
     * 发布用户关注事件
     */
    void publishUserFollowEvent(Long senderId, Long recipientId);
    
    /**
     * 发布比赛积分变化事件
     */
    void publishContestRatingChangeEvent(Long recipientId, Long contestId, String contestTitle, 
                                       Integer oldRating, Integer newRating, Integer rank);
    
    /**
     * 发布系统通知事件
     */
    void publishSystemNoticeEvent(Long recipientId, String title, String content, String url);
    
    /**
     * 发布比赛提醒事件
     */
    void publishContestReminderEvent(Long contestId, MessageType reminderType, int minutes);
    
    /**
     * 发布提交结果事件
     */
    void publishSubmitResultEvent(Long userId, Long submitId, String result, Long contestId);
}
