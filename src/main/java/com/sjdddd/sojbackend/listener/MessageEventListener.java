package com.sjdddd.sojbackend.listener;

import com.sjdddd.sojbackend.model.event.MessageEvent;
import com.sjdddd.sojbackend.service.UnifiedMessageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

/**
 * 消息事件监听器
 */
@Component
@Slf4j
public class MessageEventListener {

    @Resource
    private UnifiedMessageService unifiedMessageService;

    /**
     * 处理消息事件
     */
    @EventListener
    @Async("messageTaskExecutor")
    public void handleMessageEvent(MessageEvent event) {
        try {
            log.debug("处理消息事件: type={}, sender={}, recipient={}", 
                    event.getMessageType(), event.getSenderId(), event.getRecipientId());
            
            // 发送消息
            boolean success = unifiedMessageService.sendMessage(event);
            
            if (success) {
                log.debug("消息事件处理成功: {}", event.getMessageType());
            } else {
                log.warn("消息事件处理失败: {}", event.getMessageType());
            }
            
        } catch (Exception e) {
            log.error("处理消息事件异常: {}", event, e);
        }
    }
}
