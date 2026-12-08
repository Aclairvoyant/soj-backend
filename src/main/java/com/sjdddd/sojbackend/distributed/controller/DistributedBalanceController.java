package com.sjdddd.sojbackend.distributed.controller;

import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.registry.JudgeNodeRegistry;
import com.sjdddd.sojbackend.distributed.service.ConfigDrivenStrategyManager;
import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategy;
import com.sjdddd.sojbackend.exception.BusinessException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 分布式负载均衡管理接口（与 DistributedJudgeDispatcher 共用统一策略管理器）
 */
@RestController
@RequestMapping("/distributed/balance")
@Slf4j
@Tag(name = "分布式负载均衡管理")
public class DistributedBalanceController {

    @Resource
    private ConfigDrivenStrategyManager configStrategyManager;

    @org.springframework.beans.factory.annotation.Autowired(required=false)
    private JudgeNodeRegistry judgeNodeRegistry;

    /**
     * 获取所有负载均衡策略
     */
    @GetMapping("/strategies")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取所有负载均衡策略")
    public BaseResponse<Map<String, Object>> getAllStrategies(HttpServletRequest request) {
        Map<String, LoadBalanceStrategy> strategies = configStrategyManager.getAllStrategies();

        Map<String, Object> result = new HashMap<>();
        Map<String, String> strategyInfos = new HashMap<>();

        for (Map.Entry<String, LoadBalanceStrategy> entry : strategies.entrySet()) {
            strategyInfos.put(entry.getKey(), entry.getValue().getStrategyDescription());
        }

        result.put("strategies", strategyInfos);
        result.put("defaultStrategy", configStrategyManager.getGlobalDefaultStrategyName());
        result.put("totalCount", strategyInfos.size());

        return ResultUtils.success(result);
    }

    /**
     * 测试负载均衡策略
     */
    @PostMapping("/test")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "测试负载均衡策略")
    public BaseResponse<Map<String, Object>> testStrategy(@RequestParam String strategyName,
                                                          @RequestParam(required = false) String language,
                                                          @RequestParam(required = false) Long taskId,
                                                          HttpServletRequest request) {
        if (StringUtils.isBlank(strategyName)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "策略名称不能为空");
        }

        LoadBalanceStrategy strategy = configStrategyManager.getStrategyByName(strategyName);
        if (strategy == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "不存在的负载均衡策略: " + strategyName);
        }

        strategy = newSimulation(strategy);
        try {
            List<DistributedJudgeNode> availableNodes = resolveAvailableNodes(language);
            DistributedJudgeNode selectedNode = strategy.selectNode(availableNodes, language, taskId);

            Map<String, Object> result = new HashMap<>();
            result.put("strategyName", strategyName);
            result.put("language", language);
            result.put("taskId", taskId);

            if (selectedNode != null) {
                Map<String, Object> nodeInfo = new HashMap<>();
                nodeInfo.put("nodeId", selectedNode.getNodeId());
                nodeInfo.put("nodeName", selectedNode.getNodeName());
                nodeInfo.put("ipAddress", selectedNode.getIpAddress());
                nodeInfo.put("port", selectedNode.getPort());
                nodeInfo.put("weight", selectedNode.getWeight());
                nodeInfo.put("status", selectedNode.getStatus());
                result.put("selectedNode", nodeInfo);
                result.put("success", true);
            } else {
                result.put("selectedNode", null);
                result.put("success", false);
                result.put("message", "没有可用的节点");
            }

            return ResultUtils.success(result);

        } catch (Exception e) {
            log.error("测试负载均衡策略失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "测试策略失败: " + e.getMessage());
        }
    }

    /**
     * 获取策略详情
     */
    @GetMapping("/strategy/{strategyName}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取策略详情")
    public BaseResponse<Map<String, Object>> getStrategyDetail(@PathVariable String strategyName, HttpServletRequest request) {
        if (StringUtils.isBlank(strategyName)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "策略名称不能为空");
        }

        LoadBalanceStrategy strategy = configStrategyManager.getStrategyByName(strategyName);
        if (strategy == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "不存在的负载均衡策略: " + strategyName);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("name", strategy.getStrategyName());
        result.put("description", strategy.getStrategyDescription());
        result.put("className", strategy.getClass().getSimpleName());
        result.put("isDefault", strategy.getStrategyName().equals(configStrategyManager.getGlobalDefaultStrategy().getStrategyName()));
        result.put("enabled", configStrategyManager.isStrategyEnabled(strategy.getStrategyName()));

        return ResultUtils.success(result);
    }

    /**
     * 批量测试策略（用于性能测试）
     */
    @PostMapping("/batch-test")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "批量测试策略")
    public BaseResponse<Map<String, Object>> batchTestStrategy(@RequestParam String strategyName,
                                                               @RequestParam(defaultValue = "10") Integer testCount,
                                                               @RequestParam(required = false) String language,
                                                               HttpServletRequest request) {
        if (StringUtils.isBlank(strategyName)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "策略名称不能为空");
        }

        if (testCount == null || testCount <= 0 || testCount > 100) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "测试次数必须在1-100之间");
        }

        LoadBalanceStrategy strategy = configStrategyManager.getStrategyByName(strategyName);
        if (strategy == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "不存在的负载均衡策略: " + strategyName);
        }

        strategy = newSimulation(strategy);
        try {
            List<DistributedJudgeNode> availableNodes = resolveAvailableNodes(language);
            Map<String, Integer> nodeSelectionCount = new HashMap<>();
            int successCount = 0;
            long totalTime = 0;

            for (int i = 0; i < testCount; i++) {
                long startTime = System.currentTimeMillis();
                DistributedJudgeNode selectedNode = strategy.selectNode(availableNodes, language, (long) i);
                long endTime = System.currentTimeMillis();

                totalTime += (endTime - startTime);

                if (selectedNode != null) {
                    successCount++;
                    nodeSelectionCount.merge(selectedNode.getNodeId(), 1, Integer::sum);
                }
            }

            Map<String, Object> result = new HashMap<>();
            result.put("strategyName", strategyName);
            result.put("testCount", testCount);
            result.put("successCount", successCount);
            result.put("failureCount", testCount - successCount);
            result.put("successRate", successCount * 100.0 / testCount);
            result.put("averageTime", totalTime * 1.0 / testCount);
            result.put("nodeSelectionCount", nodeSelectionCount);

            return ResultUtils.success(result);

        } catch (Exception e) {
            log.error("批量测试负载均衡策略失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "批量测试失败: " + e.getMessage());
        }
    }

    private LoadBalanceStrategy newSimulation(LoadBalanceStrategy source) {
        return switch(source.getStrategyName()) {
            case "roundRobin" -> new com.sjdddd.sojbackend.distributed.strategy.impl.RoundRobinStrategy();
            case "weightedRoundRobin" -> new com.sjdddd.sojbackend.distributed.strategy.impl.WeightedRoundRobinStrategy();
            case "leastConnections" -> new com.sjdddd.sojbackend.distributed.strategy.impl.LeastConnectionsStrategy();
            case "responseTime" -> new com.sjdddd.sojbackend.distributed.strategy.impl.ResponseTimeStrategy();
            case "consistentHash" -> new com.sjdddd.sojbackend.distributed.strategy.impl.ConsistentHashStrategy();
            default -> new com.sjdddd.sojbackend.distributed.strategy.impl.RandomStrategy();
        };
    }
    private List<DistributedJudgeNode> resolveAvailableNodes(String language) {
        if(judgeNodeRegistry==null)return java.util.List.of();
        if (StringUtils.isNotBlank(language)) {
            return judgeNodeRegistry.getAvailableNodesByLanguage(language);
        }
        return judgeNodeRegistry.getAvailableNodes();
    }
}
