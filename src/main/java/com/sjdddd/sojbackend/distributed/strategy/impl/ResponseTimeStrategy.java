package com.sjdddd.sojbackend.distributed.strategy.impl;

import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 响应时间优先负载均衡策略
 * 选择平均响应时间最短的节点
 */
@Component("responseTimeStrategy")
@Slf4j
public class ResponseTimeStrategy implements LoadBalanceStrategy {

    private static final String NODE_MONITOR_KEY_PREFIX = "distributed:node:monitor:";
    private static final double DEFAULT_RESPONSE_TIME_MS = 1000.0;
    private static final double ERROR_FALLBACK_RESPONSE_TIME_MS = 5000.0;

    @Autowired(required = false)
    private StringRedisTemplate stringRedisTemplate;

    public ResponseTimeStrategy() {
    }

    public ResponseTimeStrategy(StringRedisTemplate stringRedisTemplate) {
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

        java.util.List<DistributedJudgeNode> ties=new java.util.ArrayList<>();
        double bestTime = Double.MAX_VALUE;

        for (DistributedJudgeNode node : healthyNodes) {
            double nodeTime = getAverageResponseTime(node.getNodeId());
            if (nodeTime < bestTime) {
                bestTime = nodeTime;
                ties.clear();
                ties.add(node);
            } else if (nodeTime == bestTime) ties.add(node);
        }
        DistributedJudgeNode bestNode=ties.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(ties.size()));

        log.debug("响应时间策略选择节点: {} (平均响应时间: {}ms)", bestNode.getNodeId(), bestTime);
        return bestNode;
    }

    /**
     * 获取节点平均响应时间
     */
    private double getAverageResponseTime(String nodeId) {
        if (stringRedisTemplate == null || nodeId == null) {
            return DEFAULT_RESPONSE_TIME_MS;
        }
        try {
            Object avgResponseTimeObj = stringRedisTemplate.opsForHash().get(NODE_MONITOR_KEY_PREFIX + nodeId, "avgResponseTime");
            if (avgResponseTimeObj != null) {
                double value = Double.parseDouble(avgResponseTimeObj.toString());
                return Double.isFinite(value) && value >= 0 ? value : ERROR_FALLBACK_RESPONSE_TIME_MS;
            }
            return DEFAULT_RESPONSE_TIME_MS;
        } catch (Exception e) {
            log.warn("获取节点 {} 响应时间失败，使用默认值", nodeId, e);
            return ERROR_FALLBACK_RESPONSE_TIME_MS;
        }
    }

    @Override
    public String getStrategyName() {
        return "responseTime";
    }

    @Override
    public String getStrategyDescription() {
        return "响应时间优先策略 - 选择平均响应时间最短的节点";
    }
}
