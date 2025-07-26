package com.sjdddd.sojbackend.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.util.Date;

/**
 * 消息模板表
 * @TableName message_template
 */
@TableName(value = "message_template")
@Data
public class MessageTemplate {
    
    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    
    /**
     * 模板代码（唯一标识）
     */
    @TableField("template_code")
    private String templateCode;
    
    /**
     * 消息类型
     */
    @TableField("message_type")
    private String messageType;

    /**
     * 标题模板
     */
    @TableField("title_template")
    private String titleTemplate;

    /**
     * 内容模板
     */
    @TableField("content_template")
    private String contentTemplate;

    /**
     * URL模板
     */
    @TableField("url_template")
    private String urlTemplate;

    /**
     * 是否启用 0:禁用 1:启用
     */
    @TableField("is_active")
    private Integer isActive;
    
    /**
     * 模板描述
     */
    private String description;
    
    /**
     * 创建时间
     */
    @TableField("create_time")
    private Date createTime;

    /**
     * 更新时间
     */
    @TableField("update_time")
    private Date updateTime;

    /**
     * 是否删除 0-否 1-是
     */
    @TableLogic
    @TableField("is_delete")
    private Integer isDelete;
}
