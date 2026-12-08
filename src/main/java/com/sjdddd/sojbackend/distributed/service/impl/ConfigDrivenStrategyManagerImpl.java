package com.sjdddd.sojbackend.distributed.service.impl;

import com.sjdddd.sojbackend.distributed.config.DistributedJudgeProperties;
import com.sjdddd.sojbackend.distributed.service.ConfigDrivenStrategyManager;
import com.sjdddd.sojbackend.distributed.service.DistributedBalanceConfigService;
import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategy;
import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategyRegistry;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 配置驱动的负载均衡策略管理器实现
 * 注意：绝不将策略 Bean 放入 Redis 缓存，只缓存轻量级基础配置值
 */
@Service
@Slf4j
public class ConfigDrivenStrategyManagerImpl implements ConfigDrivenStrategyManager {

    private static final String DEFAULT_STRATEGY_FALLBACK = "roundRobin";

    @Resource private com.sjdddd.sojbackend.distributed.service.DistributedConfigReader reader;
    private String readConfig(String key,String fallback) {String value=reader.get(key);return StringUtils.isBlank(value)?fallback:value;}

    @Resource
    private LoadBalanceStrategyRegistry strategyRegistry;

    @Resource
    private DistributedJudgeProperties distributedJudgeProperties;

    @Override
    public LoadBalanceStrategy getDefaultStrategyForLanguage(String language) {
        if (StringUtils.isBlank(language)) {
            return getGlobalDefaultStrategy();
        }

        String configKey = "language." + language.toLowerCase() + ".default.strategy";
        String strategyName = readConfig(configKey, getGlobalDefaultStrategyName());

        LoadBalanceStrategy strategy = getStrategyByName(strategyName);
        if (strategy == null) {
            log.warn("未找到语言 {} 的默认策略 {}，使用全局默认策略", language, strategyName);
            return getGlobalDefaultStrategy();
        }

        log.debug("语言 {} 使用默认策略: {}", language, strategyName);
        return strategy;
    }

    @Override
    public LoadBalanceStrategy getFallbackStrategyForLanguage(String language) {
        if (StringUtils.isBlank(language)) {
            return getGlobalDefaultStrategy();
        }

        String configKey = "language." + language.toLowerCase() + ".fallback.strategy";
        String strategyName = readConfig(configKey, "leastConnections");

        LoadBalanceStrategy strategy = getStrategyByName(strategyName);
        if (strategy == null) {
            log.warn("未找到语言 {} 的备用策略 {}，使用全局默认策略", language, strategyName);
            return getGlobalDefaultStrategy();
        }

        log.debug("语言 {} 使用备用策略: {}", language, strategyName);
        return strategy;
    }

    @Override
    public LoadBalanceStrategy getGlobalDefaultStrategy() {
        String strategyName = getGlobalDefaultStrategyName();
        LoadBalanceStrategy strategy = getStrategyByName(strategyName);

        if (strategy == null) {
            log.warn("未找到全局默认策略 {}，回退至轮询策略", strategyName);
            strategy = strategyRegistry.getStrategy(DEFAULT_STRATEGY_FALLBACK);
        }
        if (strategy == null && !strategyRegistry.getAllStrategies().isEmpty()) {
            strategy = strategyRegistry.getAllStrategies().values().iterator().next();
        }
        return strategy;
    }

    @Override
    public String getGlobalDefaultStrategyName() {
        String fallback = distributedJudgeProperties != null && StringUtils.isNotBlank(distributedJudgeProperties.getDefaultStrategy())
                ? distributedJudgeProperties.getDefaultStrategy()
                : DEFAULT_STRATEGY_FALLBACK;
        return readConfig("global.default.strategy", fallback);
    }

    @Override
    public LoadBalanceStrategy getStrategyByName(String strategyName) {
        if (StringUtils.isBlank(strategyName)) {
            return null;
        }
        LoadBalanceStrategy strategy = strategyRegistry.getStrategy(strategyName);
        if (strategy == null) {
            log.warn("未找到负载均衡策略: {}", strategyName);
        }
        return strategy;
    }

    @Override
    public boolean hasStrategy(String strategyName) {
        return strategyRegistry.hasStrategy(strategyName);
    }

    @Override
    public Map<String, LoadBalanceStrategy> getAllStrategies() {
        return strategyRegistry.getAllStrategies();
    }

    @Override
    public boolean isStrategyEnabled(String strategyName) {
        if (StringUtils.isBlank(strategyName)) {
            return false;
        }
        String configKey = "strategy." + strategyName + ".enabled";
        String enabled = readConfig(configKey, "true");
        return "true".equalsIgnoreCase(enabled);
    }

    @Override
    public int getHealthCheckInterval() {
        return parseIntConfig("global.health.check.interval", 10, "健康检查间隔");
    }

    @Override
    public int getTaskTimeout() {
        return parseIntConfig("global.task.timeout", 300, "任务超时时间");
    }

    @Override
    public int getMaxRetryCount() {
        return parseIntConfig("global.max.retry.count", 3, "最大重试次数");
    }

    @Override
    public boolean isMonitoringEnabled() {
        return "true".equalsIgnoreCase(readConfig("monitoring.enabled", "true"));
    }

    @Override
    public int getMonitorCollectInterval() {
        return parseIntConfig("monitoring.collect.interval", 30, "监控数据收集间隔");
    }

    @Override
    public int getMonitorDataRetentionDays() {
        return parseIntConfig("monitoring.data.retention.days", 30, "监控数据保留天数");
    }

    @Override
    public boolean isAlertEnabled() {
        return "true".equalsIgnoreCase(readConfig("monitoring.alert.enabled", "true"));
    }

    @Override
    public int getQueueMaxSize() {
        return parseIntConfig("queue.max.size", 1000, "队列最大大小");
    }

    @Override
    public boolean isQueuePriorityEnabled() {
        return "true".equalsIgnoreCase(readConfig("queue.priority.enabled", "true"));
    }

    @Override
    public boolean isDeadLetterEnabled() {
        return "true".equalsIgnoreCase(readConfig("queue.dead.letter.enabled", "true"));
    }

    @Override
    public int getRedisCacheTtl(String cacheType) {
        String configKey = "redis." + cacheType + ".cache.ttl";
        int defaultVal = 300;
        if ("monitor".equals(cacheType)) {
            defaultVal = 60;
        } else if ("config".equals(cacheType)) {
            defaultVal = 600;
        }
        return parseIntConfig(configKey, defaultVal, "Redis缓存TTL(" + cacheType + ")");
    }

    @Override
    public boolean isWebSocketEnabled() {
        return "true".equalsIgnoreCase(readConfig("websocket.enabled", "true"));
    }

    @Override
    public int getWebSocketPushInterval() {
        return parseIntConfig("websocket.push.interval", 1, "WebSocket推送间隔");
    }

    @Override
    public int getWebSocketMaxConnections() {
        return parseIntConfig("websocket.max.connections", 100, "WebSocket最大连接数");
    }

    @Override
    @CacheEvict(value = "configCache", allEntries = true)
    public void refreshConfigCache() {
        log.info("分布式配置缓存已刷新");
    }

    @Override
    public AlertRuleConfig getAlertRuleConfig(String ruleName) {
        if (StringUtils.isBlank(ruleName)) {
            return new AlertRuleConfig(false, "", 0, 1);
        }

        String baseKey = "alert.rule." + ruleName;
        boolean enabled = "true".equalsIgnoreCase(readConfig(baseKey + ".enabled", "false"));
        String condition = readConfig(baseKey + ".condition", "");
        int duration = parseIntConfig(baseKey + ".duration", 0, "告警规则持续时间(" + ruleName + ")");
        int level = parseIntConfig(baseKey + ".level", 1, "告警规则级别(" + ruleName + ")");

        return new AlertRuleConfig(enabled, condition, duration, level);
    }

    private int parseIntConfig(String key, int defaultValue, String label) {
        String raw = readConfig(key, String.valueOf(defaultValue));
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            log.warn("{}配置格式错误: {}, 使用默认值 {}", label, raw, defaultValue);
            return defaultValue;
        }
    }
}
