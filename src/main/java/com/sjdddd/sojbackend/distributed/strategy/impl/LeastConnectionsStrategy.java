package com.sjdddd.sojbackend.distributed.strategy.impl;

import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 最少连接数负载均衡策略
 */
@Component("leastConnectionsStrategy")
@Slf4j
public class LeastConnectionsStrategy implements LoadBalanceStrategy {

    private static final String NODE_MONITOR_KEY_PREFIX = "distributed:node:monitor:";
    private static final String RESERVATION_KEY_PREFIX = "distributed:node:activeConnections:";

    @Autowired(required = false)
    private StringRedisTemplate stringRedisTemplate;

    public LeastConnectionsStrategy() {
    }

    public LeastConnectionsStrategy(StringRedisTemplate stringRedisTemplate) {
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
        int minActiveConnections = Integer.MAX_VALUE;

        for (DistributedJudgeNode node : healthyNodes) {
            int activeConnections = getNodeActiveConnections(node.getNodeId());
            log.debug("节点 {} 当前活跃连接/任务数: {}", node.getNodeId(), activeConnections);
            if (activeConnections < minActiveConnections) {
                minActiveConnections = activeConnections;
                ties.clear();
                ties.add(node);
            } else if (activeConnections == minActiveConnections) ties.add(node);
        }
        DistributedJudgeNode selectedNode=ties.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(ties.size()));

        log.debug("最少连接策略选择节点: {} (活跃数: {})", selectedNode.getNodeId(), minActiveConnections);
        return selectedNode;
    }

    /** 沙箱实际执行数与后端预留数使用各自的 UTF-8 协议，取较大值。 */
    private int getNodeActiveConnections(String nodeId) {
        if (stringRedisTemplate == null || nodeId == null) return 0;
        int active = 0;
        int reserved = 0;
        try {
            Object value = stringRedisTemplate.opsForHash().get(NODE_MONITOR_KEY_PREFIX + nodeId, "activeTasks");
            if (value != null) active = Math.max(0, Integer.parseInt(value.toString()));
        } catch (RuntimeException e) {
            log.debug("读取节点 {} 监控任务数失败: {}", nodeId, e.getMessage());
        }
        try {
            String value = stringRedisTemplate.opsForValue().get(RESERVATION_KEY_PREFIX + nodeId);
            if (value != null) reserved = Math.max(0, Integer.parseInt(value));
        } catch (RuntimeException e) {
            log.debug("读取节点 {} 预留数失败: {}", nodeId, e.getMessage());
        }
        return Math.max(active, reserved);
    }

    @Override
    public String getStrategyName() {
        return "leastConnections";
    }

    @Override
    public String getStrategyDescription() {
        return "最少连接策略 - 选择当前活跃连接数最少的节点";
    }
}
