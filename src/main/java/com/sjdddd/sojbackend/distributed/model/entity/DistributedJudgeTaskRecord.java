package com.sjdddd.sojbackend.distributed.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 分布式判题任务记录
 * @TableName distributed_judge_task_record
 */
@TableName(value = "distributed_judge_task_record")
@Data
public class DistributedJudgeTaskRecord implements Serializable {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 判题任务ID（对应question_submit表的id）
     */
    private Long taskId;

    /**
     * 执行节点ID
     */
    private String nodeId;

    /**
     * 编程语言
     */
    private String language;

    /**
     * 负载均衡策略
     */
    private String balanceStrategy;

    /**
     * 开始时间
     */
    private Date startTime;

    /**
     * 结束时间
     */
    private Date endTime;

    /**
     * 执行耗时(ms)
     */
    private Integer executeTime;

    /**
     * 执行状态：0-排队，1-执行中，2-成功，3-失败
     */
    private Integer status;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 任务优先级：HIGH, MEDIUM, LOW
     */
    private String priority;

    /**
     * 执行进度（0-100）
     */
    private Integer progress;

    /**
     * 任务详情（JSON格式）
     */
    private String taskDetails;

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