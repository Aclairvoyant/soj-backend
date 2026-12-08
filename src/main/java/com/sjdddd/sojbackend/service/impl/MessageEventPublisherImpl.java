package com.sjdddd.sojbackend.service.impl;

import com.sjdddd.sojbackend.model.enums.MessageType;
import com.sjdddd.sojbackend.model.event.*;
import com.sjdddd.sojbackend.service.MessageEventPublisher;
import com.sjdddd.sojbackend.service.UnifiedMessageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

/**
 * 消息事件发布器实现
 */
@Service
@Slf4j
public class MessageEventPublisherImpl implements MessageEventPublisher {

    @Resource
    private ApplicationEventPublisher applicationEventPublisher;

    @Resource
    private UnifiedMessageService unifiedMessageService;

    @Override
    public void publishEvent(MessageEvent event) {
        try {
            // 使用Spring事件机制发布事件
            applicationEventPublisher.publishEvent(event);
            
            // 同时直接发送消息（确保可靠性）
            unifiedMessageService.sendMessage(event);
            
        } catch (Exception e) {
            log.error("发布消息事件失败: {}", event, e);
        }
    }

    @Override
    public void publishPostLikedEvent(Long senderId, Long recipientId, Long postId, String postTitle) {
        if (senderId.equals(recipientId)) {
            return; // 不给自己发送消息
        }
        
        PostLikedEvent event = new PostLikedEvent(senderId, recipientId, postId, postTitle);
        publishEvent(event);
    }

    @Override
    public void publishPostCommentEvent(Long senderId, Long recipientId, Long postId, String postTitle, String commentContent) {
        if (senderId.equals(recipientId)) {
            return; // 不给自己发送消息
        }
        
        MessageEvent event = new MessageEvent(MessageType.COMMENT_POST, senderId, recipientId) {
            @Override
            public String generateAggregateKey() {
                return String.format("%s_%d_%d", getMessageType().getCode(), getRecipientId(), postId);
            }

            @Override
            public String generateUrl() {
                return "/post/" + postId;
            }
        };
        
        event.setSourceType("POST");
        event.setSourceId(postId);
        event.addData("postId", postId);
        event.addData("postTitle", postTitle);
        event.addData("commentContent", commentContent);
        
        publishEvent(event);
    }

    @Override
    public void publishCommentReplyEvent(Long senderId, Long recipientId, Long postId, Long commentId, String replyContent) {
        if (senderId.equals(recipientId)) {
            return; // 不给自己发送消息
        }
        
        MessageEvent event = new MessageEvent(MessageType.REPLY_COMMENT, senderId, recipientId) {
            @Override
            public String generateAggregateKey() {
                return String.format("%s_%d_%d", getMessageType().getCode(), getRecipientId(), commentId);
            }

            @Override
            public String generateUrl() {
                return "/post/" + postId;
            }
        };
        
        event.setSourceType("COMMENT");
        event.setSourceId(commentId);
        event.addData("postId", postId);
        event.addData("commentId", commentId);
        event.addData("replyContent", replyContent);
        
        publishEvent(event);
    }

    @Override
    public void publishPostFavourEvent(Long senderId, Long recipientId, Long postId, String postTitle) {
        if (senderId.equals(recipientId)) {
            return; // 不给自己发送消息
        }
        
        MessageEvent event = new MessageEvent(MessageType.FAVOUR_POST, senderId, recipientId) {
            @Override
            public String generateAggregateKey() {
                return String.format("%s_%d_%d", getMessageType().getCode(), getRecipientId(), postId);
            }

            @Override
            public String generateUrl() {
                return "/post/" + postId;
            }
        };
        
        event.setSourceType("POST");
        event.setSourceId(postId);
        event.addData("postId", postId);
        event.addData("postTitle", postTitle);
        
        publishEvent(event);
    }

    @Override
    public void publishUserFollowEvent(Long senderId, Long recipientId) {
        if (senderId.equals(recipientId)) {
            return; // 不能关注自己
        }
        
        MessageEvent event = new MessageEvent(MessageType.FOLLOW_USER, senderId, recipientId) {
            @Override
            public String generateAggregateKey() {
                return String.format("%s_%d", getMessageType().getCode(), getRecipientId());
            }

            @Override
            public String generateUrl() {
                return "/user/" + getSenderId();
            }
        };
        
        event.setSourceType("USER");
        event.setSourceId(senderId);
        event.addData("followerId", senderId);
        
        publishEvent(event);
    }

    @Override
    public void publishContestRatingChangeEvent(Long recipientId, Long contestId, String contestTitle, 
                                              Integer oldRating, Integer newRating, Integer rank) {
        ContestRatingChangedEvent event = new ContestRatingChangedEvent(
                recipientId, contestId, contestTitle, oldRating, newRating, rank);
        publishEvent(event);
    }

    @Override
    public void publishSystemNoticeEvent(Long recipientId, String title, String content, String url) {
        MessageEvent event = new MessageEvent(MessageType.SYSTEM_ANNOUNCEMENT, null, recipientId) {
            @Override
            public String generateAggregateKey() {
                return null; // 系统通知不聚合
            }

            @Override
            public String generateUrl() {
                return url;
            }
        };
        
        event.setSourceType("SYSTEM");
        event.addData("title", title);
        event.addData("content", content);
        
        publishEvent(event);
    }

    @Override
    public void publishContestReminderEvent(Long contestId, MessageType reminderType, int minutes) {
        // 这里需要获取比赛参与者列表，然后为每个参与者发送提醒
        // 简化实现，实际需要根据业务逻辑完善
        log.info("发布比赛提醒事件: contestId={}, type={}, minutes={}", contestId, reminderType, minutes);
    }

    @Override
    public void publishSubmitResultEvent(Long userId, Long submitId, String result, Long contestId) {
        MessageType messageType = contestId != null ? MessageType.CONTEST_SUBMIT_RESULT : MessageType.SUBMIT_RESULT;
        
        MessageEvent event = new MessageEvent(messageType, null, userId) {
            @Override
            public String generateAggregateKey() {
                return null; // 提交结果不聚合
            }

            @Override
            public String generateUrl() {
                return contestId != null ? "/contest/" + contestId + "/submissions?submissionId=" + submitId
                        : "/question_submit?submissionId=" + submitId;
            }
        };
        
        event.setSourceType("SUBMIT");
        event.setSourceId(submitId);
        event.addData("submitId", submitId);
        event.addData("result", result);
        if (contestId != null) {
            event.addData("contestId", contestId);
        }
        
        publishEvent(event);
    }
}
