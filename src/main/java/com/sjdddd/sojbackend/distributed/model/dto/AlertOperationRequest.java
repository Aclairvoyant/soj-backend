package com.sjdddd.sojbackend.distributed.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 告警操作请求
 */
@Data
public class AlertOperationRequest implements Serializable {

    /**
     * 处理备注/忽略原因（可选）
     */
    private String remark;

    private static final long serialVersionUID = 1L;
}