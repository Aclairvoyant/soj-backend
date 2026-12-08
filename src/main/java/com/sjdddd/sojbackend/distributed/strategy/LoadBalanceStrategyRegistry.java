package com.sjdddd.sojbackend.distributed.strategy;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 统一的负载均衡策略注册中心
 * 自动收集并注册所有 LoadBalanceStrategy Bean，避免重复维护策略映射或将策略 Bean 序列化进缓存
 */
@Component
@Slf4j
public class LoadBalanceStrategyRegistry {

    private final Map<String, LoadBalanceStrategy> strategyMap;

    public LoadBalanceStrategyRegistry(List<LoadBalanceStrategy> strategies) {
        Map<String, LoadBalanceStrategy> map = new LinkedHashMap<>();
        if (strategies != null) {
            for (LoadBalanceStrategy strategy : strategies) {
                if (strategy != null && StringUtils.isNotBlank(strategy.getStrategyName())) {
                    map.put(strategy.getStrategyName(), strategy);
                    log.info("注册负载均衡策略: {} - {}", strategy.getStrategyName(), strategy.getStrategyDescription());
                }
            }
        }
        this.strategyMap = Collections.unmodifiableMap(map);
        log.info("负载均衡策略注册完成，共注册 {} 个策略: {}", this.strategyMap.size(), this.strategyMap.keySet());
    }

    public LoadBalanceStrategy getStrategy(String strategyName) {
        if (StringUtils.isBlank(strategyName)) {
            return null;
        }
        LoadBalanceStrategy direct = strategyMap.get(strategyName);
        if (direct != null) {
            return direct;
        }
        String normalized = normalizeKey(strategyName);
        for (Map.Entry<String, LoadBalanceStrategy> entry : strategyMap.entrySet()) {
            if (normalizeKey(entry.getKey()).equals(normalized)) {
                return entry.getValue();
            }
        }
        return null;
    }

    public boolean hasStrategy(String strategyName) {
        return getStrategy(strategyName) != null;
    }

    private String normalizeKey(String key) {
        return key.replace("_", "").replace("-", "").toLowerCase();
    }

    public Map<String, LoadBalanceStrategy> getAllStrategies() {
        return strategyMap;
    }

    public Set<String> getRegisteredStrategyNames() {
        return strategyMap.keySet();
    }
}
