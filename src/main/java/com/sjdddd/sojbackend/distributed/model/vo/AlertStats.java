package com.sjdddd.sojbackend.distributed.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 告警统计数据
 */
@Data
public class AlertStats implements Serializable {

    /**
     * 告警总数
     */
    private Long totalAlerts;

    /**
     * 待处理告警数
     */
    private Long pendingAlerts;

    /**
     * 已处理告警数
     */
    private Long handledAlerts;

    /**
     * 已忽略告警数
     */
    private Long ignoredAlerts;

    /**
     * 严重级别数量
     */
    private Long criticalCount;

    /**
     * 警告级别数量
     */
    private Long warningCount;

    /**
     * 信息级别数量
     */
    private Long infoCount;

    /**
     * 趋势数据
     */
    private List<TrendData> trendData;

    /**
     * 系统健康状态
     */
    private String systemHealth;

    private static final long serialVersionUID = 1L;
}