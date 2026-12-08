package com.sjdddd.sojbackend.distributed.client;

import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;

/**
 * 远程判题客户端接口
 */
public interface RemoteJudgeClient {
    
    /**
     * 在远程节点执行代码
     *
     * @param node 判题节点
     * @param request 执行请求
     * @return 执行结果
     */
    ExecuteCodeResponse executeCode(DistributedJudgeNode node, ExecuteCodeRequest request);
    
    /**
     * 检查节点健康状态
     *
     * @param node 判题节点
     * @return 是否健康
     */
    boolean checkHealth(DistributedJudgeNode node);
}