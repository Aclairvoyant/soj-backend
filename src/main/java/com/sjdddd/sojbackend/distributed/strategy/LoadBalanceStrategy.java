package com.sjdddd.sojbackend.distributed.strategy;

import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.model.enums.NodeStatusEnum;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;

import java.util.Collections;
import java.util.List;

/**
 * 统一的分布式判题负载均衡策略接口
 */
public interface LoadBalanceStrategy {

    /**
     * 从可用节点中选择一个节点
     *
     * @param availableNodes 候选节点列表
     * @param language       编程语言（可选）
     * @param taskId         任务ID（用于一致性哈希等会话保持策略）
     * @return 选中的健康节点，如果没有可用节点则返回 null
     */
    DistributedJudgeNode selectNode(List<DistributedJudgeNode> availableNodes, String language, Long taskId);

    /**
     * 基于执行请求选择节点的便捷方法
     */
    default DistributedJudgeNode selectNode(List<DistributedJudgeNode> availableNodes,
                                            ExecuteCodeRequest request,
                                            Long taskId) {
        String language = request != null ? request.getLanguage() : null;
        return selectNode(availableNodes, language, taskId);
    }

    /**
     * 基于执行请求选择节点的便捷方法（无任务ID）
     */
    default DistributedJudgeNode selectNode(List<DistributedJudgeNode> availableNodes, ExecuteCodeRequest request) {
        return selectNode(availableNodes, request, null);
    }

    /**
     * 过滤掉空节点及非 ONLINE 状态的异常/离线节点
     */
    default List<DistributedJudgeNode> filterHealthyNodes(List<DistributedJudgeNode> availableNodes) {
        if (availableNodes == null || availableNodes.isEmpty()) {
            return Collections.emptyList();
        }
        return availableNodes.stream()
                .filter(node -> node != null && NodeStatusEnum.ONLINE.getValue().equals(node.getStatus()))
                .toList();
    }

    /**
     * 获取策略名称
     */
    String getStrategyName();

    /**
     * 获取策略描述
     */
    String getStrategyDescription();
}
