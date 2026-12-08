package com.sjdddd.sojbackend.distributed.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 分布式判题统一配置属性（支持 Spring Boot relaxed binding）
 */
@Component
@ConfigurationProperties(prefix = "distributed.judge")
@Data
public class DistributedJudgeProperties {

    /**
     * 是否启用分布式判题
     */
    private boolean enabled = false;

    /**
     * 是否启用降级机制
     */
    private boolean fallbackEnabled = true;

    /**
     * 默认负载均衡策略
     */
    private String defaultStrategy = "roundRobin";

    /**
     * 健康检查间隔时间（秒）
     */
    private int healthCheckInterval = 10;

    /**
     * 任务超时时间（秒）
     */
    private int taskTimeout = 300;

    /**
     * 远程判题请求超时时间（毫秒）
     */
    private long timeout = 300000L;

    /**
     * 连接超时时间（毫秒）
     */
    private long connectionTimeout = 10000L;

    /**
     * 最大重试次数
     */
    private int maxRetryCount = 3;

    /**
     * 节点心跳超时时间（秒）
     */
    private int heartbeatTimeout = 30;

    /**
     * 判题队列最大容量
     */
    private int maxQueueSize = 1000;

    /**
     * 告警阈值配置
     */
    private AlertConfig alert = new AlertConfig();

    @Data
    public static class AlertConfig {
        /**
         * CPU使用率告警阈值
         */
        private double cpuThreshold = 80.0;

        /**
         * 内存使用率告警阈值
         */
        private double memoryThreshold = 80.0;

        /**
         * 队列长度告警阈值
         */
        private int queueThreshold = 800;

        /**
         * 成功率告警阈值
         */
        private double successRateThreshold = 95.0;
    }
}
