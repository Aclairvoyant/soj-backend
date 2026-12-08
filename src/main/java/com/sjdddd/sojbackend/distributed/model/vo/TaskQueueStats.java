package com.sjdddd.sojbackend.distributed.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 任务队列统计数据
 */
@Data
public class TaskQueueStats implements Serializable {

    /**
     * 待处理任务数
     */
    private Long pendingCount;

    /**
     * 执行中任务数
     */
    private Long runningCount;

    /**
     * 已完成任务数
     */
    private Long completedCount;

    /**
     * 失败任务数
     */
    private Long failedCount;

    /**
     * 队列状态：RUNNING, PAUSED, ERROR
     */
    private String status;

    /**
     * 任务处理吞吐量（每分钟）
     */
    private Double throughput;

    /**
     * 平均等待时间（秒）
     */
    private Double avgWaitTime;

    /**
     * 平均处理时间（秒）
     */
    private Double avgProcessTime;

    private static final long serialVersionUID = 1L;
}