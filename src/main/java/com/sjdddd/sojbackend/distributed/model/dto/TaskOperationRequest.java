package com.sjdddd.sojbackend.distributed.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 任务操作请求
 */
@Data
public class TaskOperationRequest implements Serializable {

    /**
     * 任务ID
     */
    private Long taskId;

    private static final long serialVersionUID = 1L;
}