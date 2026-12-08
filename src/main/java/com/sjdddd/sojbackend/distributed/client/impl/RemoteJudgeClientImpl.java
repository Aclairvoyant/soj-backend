package com.sjdddd.sojbackend.distributed.client.impl;

import com.sjdddd.sojbackend.distributed.client.RemoteJudgeClient;
import com.sjdddd.sojbackend.distributed.config.DistributedJudgeProperties;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * 远程判题客户端实现
 * 使用 Spring Boot 4 RestClient 与远程判题节点交互
 */
@Component
@Slf4j
public class RemoteJudgeClientImpl implements RemoteJudgeClient {

    @Value("${sandbox.auth-header:X-Sandbox-Auth}")
    private String sandboxAuthHeader = "X-Sandbox-Auth";
    private static final String EXECUTE_CODE_PATH = "/api/judge/execute";
    private static final String HEALTH_CHECK_PATH = "/api/judge/health";

    @Resource
    @Qualifier("distributedJudgeRestClient")
    private RestClient restClient;
    @Resource @Qualifier("distributedJudgeHealthClient") private RestClient healthClient;

    @Resource
    private DistributedJudgeProperties distributedJudgeProperties;

    @Value("${sandbox.auth-secret:}")
    private String sandboxAuthSecret;

    @Override
    public ExecuteCodeResponse executeCode(DistributedJudgeNode node, ExecuteCodeRequest request) {
        if (node == null || request == null) {
            return null;
        }

        if(node.getIpAddress()==null || node.getPort()==null)return ExecuteCodeResponse.systemError("节点地址无效");
        try {
            var spec=restClient.post().uri(buildNodeUrl(node,EXECUTE_CODE_PATH)).contentType(MediaType.APPLICATION_JSON)
                .header("X-Node-Id",node.getNodeId()).header("X-Request-Id",generateRequestId());
            if(StringUtils.isNotBlank(sandboxAuthSecret))spec.header(sandboxAuthHeader,sandboxAuthSecret);
            var result=spec.body(request).retrieve().body(ExecuteCodeResponse.class);
            return result!=null?result:ExecuteCodeResponse.systemError("节点返回空结果");
        } catch(org.springframework.web.client.RestClientResponseException e) {
            log.error("节点 {} HTTP {}",node.getNodeId(),e.getStatusCode());
            return ExecuteCodeResponse.systemError("节点 HTTP "+e.getStatusCode().value());
        } catch(Exception e) {return ExecuteCodeResponse.systemError("节点请求失败: "+e.getMessage());}
    }

    @Override public boolean checkHealth(DistributedJudgeNode node) {
        if(node==null || node.getIpAddress()==null || node.getPort()==null)return false;
        try {return "ok".equals(healthClient.get().uri(buildNodeUrl(node,HEALTH_CHECK_PATH)).retrieve().body(String.class));}
        catch(Exception e){return false;}
    }

    private long getRequestTimeoutMs() {
        if (distributedJudgeProperties != null && distributedJudgeProperties.getTimeout() > 0) {
            return distributedJudgeProperties.getTimeout();
        }
        return 300000L;
    }

    private long getConnectionTimeoutMs() {
        if (distributedJudgeProperties != null && distributedJudgeProperties.getConnectionTimeout() > 0) {
            return distributedJudgeProperties.getConnectionTimeout();
        }
        return 10000L;
    }

    private String buildNodeUrl(DistributedJudgeNode node, String path) {
        return String.format("http://%s:%d%s",
                node.getIpAddress(),
                node.getPort(),
                path);
    }

    private String generateRequestId() {
        return System.currentTimeMillis() + "-" + Thread.currentThread().threadId();
    }
}
