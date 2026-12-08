package com.sjdddd.sojbackend.distributed.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 创建测试告警请求
 */
@Data
public class CreateTestAlertRequest implements Serializable {

    /**
     * 告警级别：1-信息，2-警告，3-错误，4-严重
     */
    private Integer alertLevel;

    /**
     * 告警类型：SYSTEM, NODE, PERFORMANCE, SECURITY
     */
    private String alertType;

    private static final long serialVersionUID = 1L;
}