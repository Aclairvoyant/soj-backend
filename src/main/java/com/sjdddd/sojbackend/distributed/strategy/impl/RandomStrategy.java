package com.sjdddd.sojbackend.distributed.strategy.impl;

import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 随机负载均衡策略
 */
@Component("randomStrategy")
@Slf4j
public class RandomStrategy implements LoadBalanceStrategy {

    @Override
    public DistributedJudgeNode selectNode(List<DistributedJudgeNode> availableNodes, String language, Long taskId) {
        List<DistributedJudgeNode> healthyNodes = filterHealthyNodes(availableNodes);
        if (healthyNodes.isEmpty()) {
            return null;
        }
        if (healthyNodes.size() == 1) {
            return healthyNodes.get(0);
        }

        int index = ThreadLocalRandom.current().nextInt(healthyNodes.size());
        DistributedJudgeNode selectedNode = healthyNodes.get(index);
        log.debug("随机策略选择节点: {} (索引: {})", selectedNode.getNodeId(), index);
        return selectedNode;
    }

    @Override
    public String getStrategyName() {
        return "random";
    }

    @Override
    public String getStrategyDescription() {
        return "随机策略 - 随机选择可用节点";
    }
}
