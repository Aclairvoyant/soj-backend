package com.sjdddd.sojbackend.judge.codesandbox.Impl;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONUtil;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBox;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 远程代码沙箱调用实现
 */
@Slf4j
@Component
public class RemoteSandBoxImpl implements CodeSandBox {

    @Value("${sandbox.auth-header:X-Sandbox-Auth}")
    private String sandboxAuthHeader = "X-Sandbox-Auth";
    private static final String LEGACY_AUTH_HEADER = "auth";

    @Value("${codesandbox.remote-url:http://localhost:8090/executeCode}")
    private String remoteUrl;

    @Value("${sandbox.auth-secret:}")
    private String sandboxAuthSecret;

    @Value("${distributed.judge.timeout:300000}")
    private int timeoutMs = 300000;

    @Override
    public ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest) {
        log.debug("执行远程代码沙箱: {}", remoteUrl);
        String json = JSONUtil.toJsonStr(executeCodeRequest);
        HttpRequest request = HttpUtil.createPost(remoteUrl)
                .contentType("application/json").timeout(timeoutMs)
                .body(json);
        if (StringUtils.isNotBlank(sandboxAuthSecret)) {
            request.header(sandboxAuthHeader, sandboxAuthSecret);
            request.header(LEGACY_AUTH_HEADER, sandboxAuthSecret);
        }
        try (var response = request.execute()) {
            if (!response.isOk()) {
                return ExecuteCodeResponse.systemError("沙箱 HTTP " + response.getStatus());
            }
            String body = response.body();
            if (StringUtils.isBlank(body)) return ExecuteCodeResponse.systemError("沙箱返回结果为空");
            ExecuteCodeResponse result = JSONUtil.toBean(body, ExecuteCodeResponse.class);
            if (result == null || result.getStatus() == null || result.getJudgeInfo() == null) {
                return ExecuteCodeResponse.systemError("沙箱返回无效结果");
            }
            return result;
        } catch (Exception e) {
            log.error("远程沙箱请求失败", e);
            return ExecuteCodeResponse.systemError("沙箱请求失败: " + e.getMessage());
        }
    }
}
