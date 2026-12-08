package com.sjdddd.sojbackend.listener;

import com.sjdddd.sojbackend.model.event.MessagePushEvent;
import com.sjdddd.sojbackend.service.RealTimePushService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

/**
 * 消息推送事件监听器
 */
@Component
@Slf4j
public class MessagePushEventListener {

    @Resource
    private RealTimePushService realTimePushService;

    /**
     * 处理消息推送事件
     */
    @EventListener
    @Async("messageTaskExecutor")
    public void handleMessagePushEvent(MessagePushEvent event) {
        try {
            log.debug("处理消息推送事件: type={}, userId={}, contestId={}", 
                    event.getPushType(), event.getUserId(), event.getContestId());
            
            switch (event.getPushType()) {
                case TO_USER:
                    realTimePushService.pushToUser(event.getUserId(), event.getMessage());
                    break;
                case TO_CONTEST:
                    realTimePushService.pushToContest(event.getContestId(), event.getMessage());
                    break;
                case TO_ALL_ONLINE:
                    realTimePushService.pushToAllOnlineUsers(event.getMessage());
                    break;
                default:
                    log.warn("未知的推送类型: {}", event.getPushType());
            }
            
        } catch (Exception e) {
            log.error("处理消息推送事件异常: {}", event, e);
        }
    }
}
