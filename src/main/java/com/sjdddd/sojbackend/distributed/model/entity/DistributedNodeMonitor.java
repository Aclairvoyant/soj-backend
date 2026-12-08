package com.sjdddd.sojbackend.distributed.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 节点监控数据实体
 */
@TableName(value = "distributed_node_monitor")
@Data
public class DistributedNodeMonitor implements Serializable {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 节点ID
     */
    private String nodeId;

    /**
     * CPU使用率
     */
    private BigDecimal cpuUsage;

    /**
     * 内存使用率
     */
    private BigDecimal memoryUsage;

    /**
     * 磁盘使用率
     */
    private BigDecimal diskUsage;

    /**
     * 活跃任务数
     */
    private Integer activeTasks;

    /**
     * 总任务数
     */
    private Integer totalTasks;

    /**
     * 成功任务数
     */
    private Integer successTasks;

    /**
     * 失败任务数
     */
    private Integer failedTasks;

    /**
     * 平均响应时间(ms)
     */
    private Integer avgResponseTime;

    /**
     * 记录时间
     */
    private Date recordTime;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}