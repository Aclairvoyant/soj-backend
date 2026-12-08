package com.sjdddd.sojbackend.judge.codesandbox;

import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;

/**
 * 分布式代码沙箱接口
 * 支持传递任务ID进行任务追踪
 */
public interface DistributedCodeSandBox extends CodeSandBox {

    /**
     * 执行代码（带任务ID）
     * @param executeCodeRequest 代码执行请求
     * @param taskId 任务ID，用于任务追踪
     * @return 代码执行响应
     */
    ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest, Long taskId);

    /**
     * 执行代码（完整参数）
     * @param executeCodeRequest 代码执行请求
     * @param taskId 任务ID，用于任务追踪
     * @param isContest 是否为比赛判题
     * @return 代码执行响应
     */
    ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest, Long taskId, boolean isContest);
}