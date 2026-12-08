package com.sjdddd.sojbackend.judge.codesandbox.Impl;

import com.sjdddd.sojbackend.distributed.dispatcher.DistributedJudgeDispatcher;
import com.sjdddd.sojbackend.judge.codesandbox.DistributedCodeSandBox;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 分布式代码沙箱实现
 * 将判题任务分发到远程分布式判题节点
 */
@Component
@Slf4j
@ConditionalOnProperty(prefix = "distributed.judge", name = "enabled", havingValue = "true")
public class DistributedSandBoxImpl implements DistributedCodeSandBox {

    @Resource
    private DistributedJudgeDispatcher distributedJudgeDispatcher;

    @Override
    public ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest) {
        return executeCode(executeCodeRequest, null, false);
    }

    @Override
    public ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest, Long taskId) {
        return executeCode(executeCodeRequest, taskId, false);
    }

    @Override
    public ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest, Long taskId, boolean isContest) {
        log.info("使用分布式判题节点执行代码，语言: {}，任务ID: {}，比赛判题: {}",
                executeCodeRequest != null ? executeCodeRequest.getLanguage() : "未知", taskId, isContest);

        if (executeCodeRequest == null) {
            return ExecuteCodeResponse.systemError("执行请求不能为空");
        }

        if (executeCodeRequest.getInputList() == null || executeCodeRequest.getInputList().isEmpty()) {
            log.warn("输入列表为空，可能是题目配置问题");
        }

        if (executeCodeRequest.getCode() == null || executeCodeRequest.getCode().trim().isEmpty()) {
            return ExecuteCodeResponse.systemError("代码不能为空");
        }

        if (executeCodeRequest.getLanguage() == null || executeCodeRequest.getLanguage().trim().isEmpty()) {
            return ExecuteCodeResponse.systemError("编程语言不能为空");
        }

        try {
            ExecuteCodeResponse response = distributedJudgeDispatcher.dispatch(executeCodeRequest, taskId, isContest);
            if (response == null) {
                log.error("分布式判题分发器返回空结果");
                return ExecuteCodeResponse.systemError("判题分发失败");
            }

            log.info("分布式判题执行完成，状态: {}, 耗时: {}ms",
                    response.getStatus(),
                    (response.getJudgeInfo() != null ? response.getJudgeInfo().getTime() : "未知"));

            return response;
        } catch (Exception e) {
            log.error("分布式判题执行异常", e);
            return ExecuteCodeResponse.systemError("分布式判题执行异常: " + e.getMessage());
        }
    }
}
