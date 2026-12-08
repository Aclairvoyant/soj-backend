package com.sjdddd.sojbackend.distributed.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 任务队列配置实体
 */
@TableName(value = "distributed_task_queue_config")
@Data
public class TaskQueueConfig implements Serializable {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 最大并发任务数
     */
    private Integer maxConcurrency;

    /**
     * 任务超时时间（秒）
     */
    private Integer taskTimeout;

    /**
     * 最大重试次数
     */
    private Integer maxRetryCount;

    /**
     * 清理策略：AUTO, MANUAL
     */
    private String cleanupStrategy;

    /**
     * 任务记录保留天数
     */
    private Integer retentionDays;

    /**
     * 配置是否启用：0-禁用，1-启用
     */
    private Integer isEnabled;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    /**
     * 是否删除：0-未删除，1-已删除
     */
    @TableLogic
    private Integer isDelete;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}