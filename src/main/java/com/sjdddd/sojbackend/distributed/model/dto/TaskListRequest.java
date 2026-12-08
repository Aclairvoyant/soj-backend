package com.sjdddd.sojbackend.distributed.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 任务列表查询请求
 */
@Data
public class TaskListRequest implements Serializable {

    /**
     * 当前页码
     */
    private Integer current;

    /**
     * 每页大小
     */
    private Integer size;

    /**
     * 任务状态筛选（可选）：PENDING, RUNNING, COMPLETED, FAILED, CANCELLED
     */
    private String status;

    /**
     * 优先级筛选（可选）：HIGH, MEDIUM, LOW
     */
    private String priority;

    /**
     * 节点ID筛选（可选）
     */
    private String nodeId;

    private java.util.Date startTime;
    private java.util.Date endTime;
    private String language;

    private static final long serialVersionUID = 1L;
}