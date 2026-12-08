package com.sjdddd.sojbackend.distributed.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 节点性能日统计实体
 */
@TableName(value = "distributed_node_performance_daily")
@Data
public class DistributedNodePerformanceDaily implements Serializable {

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
     * 统计日期
     */
    private Date statDate;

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
     * 最大响应时间(ms)
     */
    private Integer maxResponseTime;

    /**
     * 最小响应时间(ms)
     */
    private Integer minResponseTime;

    /**
     * 平均CPU使用率
     */
    private BigDecimal avgCpuUsage;

    /**
     * 平均内存使用率
     */
    private BigDecimal avgMemoryUsage;

    /**
     * 平均磁盘使用率
     */
    private BigDecimal avgDiskUsage;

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

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}