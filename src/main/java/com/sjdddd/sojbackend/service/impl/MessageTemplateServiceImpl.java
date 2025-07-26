package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sjdddd.sojbackend.mapper.MessageTemplateMapper;
import com.sjdddd.sojbackend.model.entity.MessageTemplate;
import com.sjdddd.sojbackend.model.entity.UnifiedMessage;
import com.sjdddd.sojbackend.model.enums.MessageType;
import com.sjdddd.sojbackend.service.MessageTemplateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 消息模板服务实现
 */
@Service
@Slf4j
public class MessageTemplateServiceImpl extends ServiceImpl<MessageTemplateMapper, MessageTemplate>
        implements MessageTemplateService {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private ObjectMapper objectMapper;

    private static final String TEMPLATE_CACHE_KEY = "message:template:";
    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\{([^}]+)\\}");

    @Override
    public MessageTemplate getByTemplateCode(String templateCode) {
        // 先从缓存获取
        String cacheKey = TEMPLATE_CACHE_KEY + templateCode;
        try {
            Object cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                // 从JSON字符串反序列化为MessageTemplate对象
                return objectMapper.readValue(cached.toString(), MessageTemplate.class);
            }
        } catch (Exception e) {
            log.warn("获取模板缓存失败: templateCode={}", templateCode, e);
        }

        // 从数据库查询
        LambdaQueryWrapper<MessageTemplate> query = new LambdaQueryWrapper<>();
        query.eq(MessageTemplate::getTemplateCode, templateCode)
             .eq(MessageTemplate::getIsActive, 1)
             .eq(MessageTemplate::getIsDelete, 0);

        MessageTemplate template = this.getOne(query);

        // 缓存结果
        if (template != null) {
            try {
                // 将MessageTemplate序列化为JSON字符串
                String templateJson = objectMapper.writeValueAsString(template);
                redisTemplate.opsForValue().set(cacheKey, templateJson, 1, TimeUnit.HOURS);
            } catch (Exception e) {
                log.warn("缓存模板失败: templateCode={}", templateCode, e);
            }
        }

        return template;
    }

    @Override
    public MessageTemplate getByMessageType(MessageType messageType) {
        return getByTemplateCode(messageType.getCode());
    }

    @Override
    public String generateMessageContent(MessageType messageType, Map<String, Object> data) {
        MessageTemplate template = getByMessageType(messageType);
        if (template == null) {
            log.warn("未找到消息模板: messageType={}", messageType);
            return generateDefaultContent(messageType, data);
        }

        return renderTemplate(template.getContentTemplate(), data);
    }

    @Override
    public String generateAggregatedContent(MessageType messageType, int count, Map<String, Object> data) {
        if (count <= 1) {
            return generateMessageContent(messageType, data);
        }

        // 生成聚合消息内容
        switch (messageType) {
            case LIKE_POST:
                return generateLikeAggregatedContent(count, data);
            case FAVOUR_POST:
                return generateFavourAggregatedContent(count, data);
            case FOLLOW_USER:
                return generateFollowAggregatedContent(count, data);
            case CONTEST_RANKING_UPDATE:
                return generateRankingAggregatedContent(count, data);
            default:
                return generateMessageContent(messageType, data);
        }
    }

    @Override
    public UnifiedMessage createMessageFromTemplate(String templateCode, MessageType messageType, 
                                                   Long senderId, Long recipientId, Object templateData) {
        MessageTemplate template = getByTemplateCode(templateCode);
        if (template == null) {
            log.error("模板不存在: templateCode={}", templateCode);
            return null;
        }

        try {
            // 转换模板数据
            Map<String, Object> data = convertTemplateData(templateData);

            UnifiedMessage message = new UnifiedMessage();
            message.setMessageTypeEnum(messageType);
            message.setSenderId(senderId);
            message.setRecipientId(recipientId);
            message.setTemplateId(template.getId());
            message.setTemplateData(objectMapper.writeValueAsString(data));

            // 渲染内容
            if (template.getTitleTemplate() != null) {
                message.setTitle(renderTemplate(template.getTitleTemplate(), data));
            }
            if (template.getContentTemplate() != null) {
                message.setContent(renderTemplate(template.getContentTemplate(), data));
            }
            if (template.getUrlTemplate() != null) {
                message.setUrl(renderTemplate(template.getUrlTemplate(), data));
            }

            message.setStatus(0); // 未读
            message.setCreateTime(new Date());

            return message;

        } catch (Exception e) {
            log.error("从模板创建消息失败: templateCode={}", templateCode, e);
            return null;
        }
    }

    @Override
    public String renderTemplate(String template, Map<String, Object> data) {
        if (template == null || data == null) {
            return template;
        }

        try {
            String result = template;
            Matcher matcher = VARIABLE_PATTERN.matcher(template);

            while (matcher.find()) {
                String variable = matcher.group(1);
                String placeholder = matcher.group(0);
                
                Object value = getNestedValue(data, variable);
                String replacement = formatValue(variable, value);
                
                result = result.replace(placeholder, replacement);
            }

            return result;

        } catch (Exception e) {
            log.error("渲染模板失败: template={}", template, e);
            return template;
        }
    }

    @Override
    public String renderUrlTemplate(String urlTemplate, Map<String, Object> data) {
        return renderTemplate(urlTemplate, data);
    }

    @Override
    public boolean validateTemplate(String template) {
        if (template == null || template.trim().isEmpty()) {
            return false;
        }

        try {
            // 检查模板语法
            Matcher matcher = VARIABLE_PATTERN.matcher(template);
            while (matcher.find()) {
                String variable = matcher.group(1);
                if (variable.trim().isEmpty()) {
                    return false;
                }
            }
            return true;

        } catch (Exception e) {
            log.error("验证模板失败: template={}", template, e);
            return false;
        }
    }

    @Override
    public boolean saveOrUpdateTemplate(MessageTemplate template) {
        try {
            // 验证模板
            if (!validateTemplate(template.getContentTemplate())) {
                log.error("模板内容验证失败: templateCode={}", template.getTemplateCode());
                return false;
            }

            boolean result = this.saveOrUpdate(template);
            if (result) {
                // 清除缓存
                String cacheKey = TEMPLATE_CACHE_KEY + template.getTemplateCode();
                redisTemplate.delete(cacheKey);
            }

            return result;

        } catch (Exception e) {
            log.error("保存模板失败: templateCode={}", template.getTemplateCode(), e);
            return false;
        }
    }

    @Override
    public boolean toggleTemplate(Long templateId, boolean active) {
        try {
            MessageTemplate template = this.getById(templateId);
            if (template == null) {
                return false;
            }

            template.setIsActive(active ? 1 : 0);
            template.setUpdateTime(new Date());

            boolean result = this.updateById(template);
            if (result) {
                // 清除缓存
                String cacheKey = TEMPLATE_CACHE_KEY + template.getTemplateCode();
                redisTemplate.delete(cacheKey);
            }

            return result;

        } catch (Exception e) {
            log.error("切换模板状态失败: templateId={}, active={}", templateId, active, e);
            return false;
        }
    }

    @Override
    public Set<String> getTemplateVariables(String template) {
        Set<String> variables = new HashSet<>();
        if (template == null) {
            return variables;
        }

        Matcher matcher = VARIABLE_PATTERN.matcher(template);
        while (matcher.find()) {
            variables.add(matcher.group(1));
        }

        return variables;
    }

    /**
     * 生成默认内容
     */
    private String generateDefaultContent(MessageType messageType, Map<String, Object> data) {
        switch (messageType) {
            case LIKE_POST:
                return "有人点赞了你的帖子";
            case COMMENT_POST:
                return "有人评论了你的帖子";
            case REPLY_COMMENT:
                return "有人回复了你的评论";
            case FAVOUR_POST:
                return "有人收藏了你的帖子";
            case FOLLOW_USER:
                return "有人关注了你";
            case RATING_CHANGE:
                return "你的积分发生了变化";
            default:
                return "你有新的消息";
        }
    }

    /**
     * 生成点赞聚合内容
     */
    private String generateLikeAggregatedContent(int count, Map<String, Object> data) {
        String postTitle = (String) data.get("postTitle");
        if (count == 2) {
            return String.format("有2人点赞了你的帖子「%s」", postTitle);
        } else {
            return String.format("有%d人点赞了你的帖子「%s」", count, postTitle);
        }
    }

    /**
     * 生成收藏聚合内容
     */
    private String generateFavourAggregatedContent(int count, Map<String, Object> data) {
        String postTitle = (String) data.get("postTitle");
        return String.format("有%d人收藏了你的帖子「%s」", count, postTitle);
    }

    /**
     * 生成关注聚合内容
     */
    private String generateFollowAggregatedContent(int count, Map<String, Object> data) {
        return String.format("有%d人关注了你", count);
    }

    /**
     * 生成排名聚合内容
     */
    private String generateRankingAggregatedContent(int count, Map<String, Object> data) {
        return String.format("比赛排名已更新%d次", count);
    }

    /**
     * 转换模板数据
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> convertTemplateData(Object templateData) {
        if (templateData == null) {
            return new HashMap<>();
        }

        if (templateData instanceof Map) {
            return (Map<String, Object>) templateData;
        }

        try {
            return objectMapper.convertValue(templateData, Map.class);
        } catch (Exception e) {
            log.warn("转换模板数据失败: {}", templateData, e);
            return new HashMap<>();
        }
    }

    /**
     * 获取嵌套值
     */
    private Object getNestedValue(Map<String, Object> data, String key) {
        if (key.contains(".")) {
            String[] parts = key.split("\\.");
            Object current = data;
            for (String part : parts) {
                if (current instanceof Map) {
                    current = ((Map<?, ?>) current).get(part);
                } else {
                    return null;
                }
            }
            return current;
        } else {
            return data.get(key);
        }
    }

    /**
     * 格式化值
     */
    private String formatValue(String variable, Object value) {
        if (value == null) {
            return "";
        }

        // 处理特殊格式
        if (variable.contains(":")) {
            String[] parts = variable.split(":");
            if (parts.length == 2) {
                String format = parts[1];
                if ("+".equals(format) && value instanceof Number) {
                    int num = ((Number) value).intValue();
                    return num > 0 ? "+" + num : String.valueOf(num);
                }
            }
        }

        return value.toString();
    }
}
