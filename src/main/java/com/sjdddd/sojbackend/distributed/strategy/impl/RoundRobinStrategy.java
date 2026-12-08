package com.sjdddd.sojbackend.distributed.strategy.impl;

import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 轮询负载均衡策略
 */
@Component("roundRobinStrategy")
@Slf4j
public class RoundRobinStrategy implements LoadBalanceStrategy {

    private static final String ROUND_ROBIN_COUNTER_KEY = "distributed:load-balance:round-robin:counter";

    private final AtomicLong localCounter = new AtomicLong(0);

    @Autowired(required = false)
    private StringRedisTemplate stringRedisTemplate;

    public RoundRobinStrategy() {
    }

    public RoundRobinStrategy(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    public DistributedJudgeNode selectNode(List<DistributedJudgeNode> availableNodes, String language, Long taskId) {
        List<DistributedJudgeNode> healthyNodes = filterHealthyNodes(availableNodes);
        if (healthyNodes.isEmpty()) {
            return null;
        }
        if (healthyNodes.size() == 1) {
            return healthyNodes.get(0);
        }

        long counter = nextCounter();
        int index = Math.floorMod(counter, healthyNodes.size());
        DistributedJudgeNode selectedNode = healthyNodes.get(index);
        log.debug("轮询策略选择节点: {} (索引: {}, 计数器: {})", selectedNode.getNodeId(), index, counter);
        return selectedNode;
    }

    private long nextCounter() {
        if (stringRedisTemplate != null) {
            try {
                Long counter = stringRedisTemplate.opsForValue().increment(ROUND_ROBIN_COUNTER_KEY);
                if (counter != null) {
                    return counter - 1;
                }
            } catch (Exception e) {
                log.warn("Redis 轮询计数器不可用，降级为本地原子计数器: {}", e.getMessage());
            }
        }
        return localCounter.getAndIncrement();
    }

    @Override
    public String getStrategyName() {
        return "roundRobin";
    }

    @Override
    public String getStrategyDescription() {
        return "轮询策略 - 按顺序依次选择可用节点";
    }
}
