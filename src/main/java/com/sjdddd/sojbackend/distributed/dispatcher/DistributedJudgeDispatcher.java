package com.sjdddd.sojbackend.distributed.dispatcher;

import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.registry.JudgeNodeRegistry;
import com.sjdddd.sojbackend.distributed.service.ConfigDrivenStrategyManager;
import com.sjdddd.sojbackend.distributed.service.DistributedJudgeTaskRecordService;
import com.sjdddd.sojbackend.distributed.service.DistributedJudgeTaskService;
import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategy;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 分布式判题任务分发器
 * 负责选择合适的判题节点并分发任务（含故障转移）
 */
@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(prefix="distributed.judge",name="enabled",havingValue="true")
@Slf4j
public class DistributedJudgeDispatcher {

    @Resource
    private JudgeNodeRegistry judgeNodeRegistry;

    @Resource
    private DistributedJudgeTaskService distributedJudgeTaskService;

    @Resource
    private DistributedJudgeTaskRecordService distributedJudgeTaskRecordService;

    @Resource
    private ConfigDrivenStrategyManager configStrategyManager;

    public ExecuteCodeResponse dispatch(ExecuteCodeRequest executeCodeRequest) {
        return dispatch(executeCodeRequest, null, false);
    }

    public ExecuteCodeResponse dispatch(ExecuteCodeRequest executeCodeRequest, Long taskId) {
        return dispatch(executeCodeRequest, taskId, false);
    }

    public ExecuteCodeResponse dispatch(ExecuteCodeRequest executeCodeRequest, Long taskId, boolean isContest) {
        String language = executeCodeRequest.getLanguage();

        List<DistributedJudgeNode> availableNodes = judgeNodeRegistry.getAvailableNodesByLanguage(language);
        if (availableNodes != null) availableNodes=availableNodes.stream().filter(distributedJudgeTaskService::isNodeAvailable).toList();
        if (availableNodes == null || availableNodes.isEmpty()) {
            log.error("没有可用的判题节点支持语言: {}", language);
            return ExecuteCodeResponse.systemError("没有可用的判题节点");
        }

        LoadBalanceStrategy strategy = selectBalanceStrategy(language, false);
        if (strategy == null) {
            log.error("未找到可用的负载均衡策略");
            return ExecuteCodeResponse.systemError("未找到可用的负载均衡策略");
        }

        DistributedJudgeNode selectedNode = strategy.selectNode(availableNodes, executeCodeRequest, taskId);
        if (selectedNode == null) {
            log.error("负载均衡策略 {} 未能选择到合适的节点", strategy.getStrategyName());
            return ExecuteCodeResponse.systemError("无法选择合适的判题节点");
        }

        log.info("选择节点 {} 执行判题任务，语言: {}，策略: {}，比赛判题: {}",
                selectedNode.getNodeId(), language, strategy.getStrategyName(), isContest);

        return executeWithRetry(selectedNode, executeCodeRequest, availableNodes, taskId, strategy, isContest);
    }

    private LoadBalanceStrategy selectBalanceStrategy(String language, boolean isFallback) {
        LoadBalanceStrategy strategy = isFallback
                ? configStrategyManager.getFallbackStrategyForLanguage(language)
                : configStrategyManager.getDefaultStrategyForLanguage(language);

        if(strategy==null || !configStrategyManager.isStrategyEnabled(strategy.getStrategyName()))strategy=configStrategyManager.getGlobalDefaultStrategy();
        if(strategy==null || !configStrategyManager.isStrategyEnabled(strategy.getStrategyName()))strategy=configStrategyManager.getAllStrategies().values().stream()
                .filter(s->configStrategyManager.isStrategyEnabled(s.getStrategyName())).findFirst().orElse(null);

        return strategy;
    }

    private ExecuteCodeResponse executeWithRetry(DistributedJudgeNode primaryNode,
                                                 ExecuteCodeRequest request,
                                                 List<DistributedJudgeNode> availableNodes,
                                                 Long taskId,
                                                 LoadBalanceStrategy strategy,
                                                 boolean isContest) {
        java.util.List<DistributedJudgeNode> remaining=new java.util.ArrayList<>(availableNodes);
        DistributedJudgeNode node=primaryNode;
        ExecuteCodeResponse response=null;
        int attempts=Math.min(Math.max(0,configStrategyManager.getMaxRetryCount())+1,remaining.size());
        for(int i=0;i<attempts && node!=null;i++) {
            Long recordId=null;
            try { if(taskId!=null)recordId=distributedJudgeTaskRecordService.recordTaskStart(taskId,node.getNodeId(),request.getLanguage(),strategy.getStrategyName(),isContest); }
            catch(Exception e){log.error("判题审计记录写入失败: {}",taskId,e);}
            try {response=distributedJudgeTaskService.executeTask(node,request);}
            catch(Exception e){response=ExecuteCodeResponse.systemError(e.getMessage());}
            recordTaskResult(recordId,response);
            if(response!=null && !response.isSystemError())return response;
            String tried=node.getNodeId();remaining.removeIf(n->n.getNodeId().equals(tried));
            strategy=selectBalanceStrategy(request.getLanguage(),true);
            node=remaining.isEmpty() || strategy==null?null:strategy.selectNode(remaining,request,taskId);
        }
        return response!=null?response:ExecuteCodeResponse.systemError("所有判题节点执行失败");
    }

    private boolean isExecutionFailed(ExecuteCodeResponse response) {
        return response != null && response.isSystemError();
    }

    private void recordTaskResult(Long recordId, ExecuteCodeResponse response) {
        if (recordId == null) {
            return;
        }
        try {
            int status;
            String errorMessage = null;
            if (response == null) {
                status = 3;
                errorMessage = "节点执行返回空结果";
            } else if (isExecutionFailed(response)) {
                status = 3;
                errorMessage = response.getMessage();
            } else {
                status = 2;
                if (response.getStatus() != null && response.getStatus() == 3) {
                    errorMessage = "判题完成: " + (response.getMessage() != null ? response.getMessage() : "");
                }
            }
            distributedJudgeTaskRecordService.recordTaskComplete(recordId, status, errorMessage);
        } catch (Exception e) {
            log.error("记录任务结果失败：recordId={}", recordId, e);
        }
    }
}
