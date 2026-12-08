package com.sjdddd.sojbackend.distributed.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量告警操作请求
 */
@Data
public class BatchAlertRequest implements Serializable {

    /**
     * 告警ID列表
     */
    private List<Long> alertIds;

    /**
     * 处理备注/忽略原因（可选）
     */
    private String remark;

    private static final long serialVersionUID = 1L;
}