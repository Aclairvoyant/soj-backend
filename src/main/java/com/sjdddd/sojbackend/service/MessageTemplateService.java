package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.sjdddd.sojbackend.model.entity.MessageTemplate;
import com.sjdddd.sojbackend.model.entity.UnifiedMessage;
import com.sjdddd.sojbackend.model.enums.MessageType;

import java.util.Map;

/**
 * 消息模板服务接口
 */
public interface MessageTemplateService extends IService<MessageTemplate> {
    
    /**
     * 根据模板代码获取模板
     */
    MessageTemplate getByTemplateCode(String templateCode);
    
    /**
     * 根据消息类型获取默认模板
     */
    MessageTemplate getByMessageType(MessageType messageType);
    
    /**
     * 生成消息内容
     */
    String generateMessageContent(MessageType messageType, Map<String, Object> data);
    
    /**
     * 生成聚合消息内容
     */
    String generateAggregatedContent(MessageType messageType, int count, Map<String, Object> data);
    
    /**
     * 从模板创建消息
     */
    UnifiedMessage createMessageFromTemplate(String templateCode, MessageType messageType, 
                                           Long senderId, Long recipientId, Object templateData);
    
    /**
     * 渲染模板内容
     */
    String renderTemplate(String template, Map<String, Object> data);
    
    /**
     * 渲染URL模板
     */
    String renderUrlTemplate(String urlTemplate, Map<String, Object> data);
    
    /**
     * 验证模板语法
     */
    boolean validateTemplate(String template);
    
    /**
     * 创建或更新模板
     */
    boolean saveOrUpdateTemplate(MessageTemplate template);
    
    /**
     * 启用/禁用模板
     */
    boolean toggleTemplate(Long templateId, boolean active);
    
    /**
     * 获取模板变量列表
     */
    java.util.Set<String> getTemplateVariables(String template);
}
