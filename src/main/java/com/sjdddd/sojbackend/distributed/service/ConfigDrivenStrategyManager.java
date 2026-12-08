package com.sjdddd.sojbackend.distributed.service;

import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategy;

import java.util.Map;

/**
 * 配置驱动的负载均衡策略管理器
 */
public interface ConfigDrivenStrategyManager {

    /**
     * 根据语言获取默认策略
     */
    LoadBalanceStrategy getDefaultStrategyForLanguage(String language);

    /**
     * 根据语言获取备用策略
     */
    LoadBalanceStrategy getFallbackStrategyForLanguage(String language);

    /**
     * 获取全局默认策略
     */
    LoadBalanceStrategy getGlobalDefaultStrategy();

    /**
     * 获取全局默认策略名称
     */
    String getGlobalDefaultStrategyName();

    /**
     * 根据策略名称获取策略实例
     */
    LoadBalanceStrategy getStrategyByName(String strategyName);

    /**
     * 检查策略是否已注册
     */
    boolean hasStrategy(String strategyName);

    /**
     * 获取所有已注册的负载均衡策略
     */
    Map<String, LoadBalanceStrategy> getAllStrategies();

    /**
     * 检查策略是否启用
     */
    boolean isStrategyEnabled(String strategyName);

    /**
     * 获取健康检查间隔（秒）
     */
    int getHealthCheckInterval();

    /**
     * 获取任务超时时间（秒）
     */
    int getTaskTimeout();

    /**
     * 获取最大重试次数
     */
    int getMaxRetryCount();

    /**
     * 是否启用监控
     */
    boolean isMonitoringEnabled();

    /**
     * 获取监控数据收集间隔（秒）
     */
    int getMonitorCollectInterval();

    /**
     * 获取监控数据保留天数
     */
    int getMonitorDataRetentionDays();

    /**
     * 是否启用告警
     */
    boolean isAlertEnabled();

    /**
     * 获取队列最大大小
     */
    int getQueueMaxSize();

    /**
     * 是否启用队列优先级
     */
    boolean isQueuePriorityEnabled();

    /**
     * 是否启用死信队列
     */
    boolean isDeadLetterEnabled();

    /**
     * 获取Redis缓存TTL配置
     */
    int getRedisCacheTtl(String cacheType);

    /**
     * 是否启用WebSocket
     */
    boolean isWebSocketEnabled();

    /**
     * 获取WebSocket推送间隔（秒）
     */
    int getWebSocketPushInterval();

    /**
     * 获取WebSocket最大连接数
     */
    int getWebSocketMaxConnections();

    /**
     * 刷新配置缓存
     */
    void refreshConfigCache();

    /**
     * 获取告警规则配置
     */
    AlertRuleConfig getAlertRuleConfig(String ruleName);

    /**
     * 告警规则配置类
     */
    class AlertRuleConfig {
        private boolean enabled;
        private String condition;
        private int duration;
        private int level;

        public AlertRuleConfig() {
            this.enabled = false;
            this.condition = "";
            this.duration = 0;
            this.level = 1;
        }

        public AlertRuleConfig(boolean enabled, String condition, int duration, int level) {
            this.enabled = enabled;
            this.condition = condition;
            this.duration = duration;
            this.level = level;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public String getCondition() {
            return condition;
        }

        public int getDuration() {
            return duration;
        }

        public int getLevel() {
            return level;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public void setCondition(String condition) {
            this.condition = condition;
        }

        public void setDuration(int duration) {
            this.duration = duration;
        }

        public void setLevel(int level) {
            this.level = level;
        }
    }
}
