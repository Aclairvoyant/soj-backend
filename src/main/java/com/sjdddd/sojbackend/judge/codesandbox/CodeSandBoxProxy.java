package com.sjdddd.sojbackend.judge.codesandbox;

import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * @Author: 沈佳栋
 * @Description: 代码沙箱代理
 * @DateTime: 2024/3/7 19:40
 **/
@Slf4j
@AllArgsConstructor
public class CodeSandBoxProxy implements DistributedCodeSandBox {

    private CodeSandBox codeSandBox;

    @Override
    public ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest) {
        log.debug("沙箱调用 language={}, taskId={}",executeCodeRequest.getLanguage(), null);
        ExecuteCodeResponse executeCodeResponse = codeSandBox.executeCode(executeCodeRequest);
        if (executeCodeResponse == null) return ExecuteCodeResponse.systemError("沙箱返回空结果");
        return executeCodeResponse;
    }

    @Override
    public ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest, Long taskId) {
        return executeCode(executeCodeRequest, taskId, false);
    }

    @Override
    public ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest, Long taskId, boolean isContest) {
        log.debug("沙箱调用 language={}, taskId={}",executeCodeRequest.getLanguage(), null);
        
        ExecuteCodeResponse executeCodeResponse;
        if (codeSandBox instanceof DistributedCodeSandBox) {
            // 如果被代理的沙箱支持分布式接口，使用分布式调用
            executeCodeResponse = ((DistributedCodeSandBox) codeSandBox).executeCode(executeCodeRequest, taskId, isContest);
        } else {
            // 否则使用普通调用
            executeCodeResponse = codeSandBox.executeCode(executeCodeRequest);
        }
        
        if (executeCodeResponse == null) return ExecuteCodeResponse.systemError("沙箱返回空结果");
        return executeCodeResponse;
    }
}
