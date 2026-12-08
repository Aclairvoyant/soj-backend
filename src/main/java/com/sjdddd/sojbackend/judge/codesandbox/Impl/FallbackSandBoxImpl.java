package com.sjdddd.sojbackend.judge.codesandbox.Impl;

import com.sjdddd.sojbackend.distributed.config.DistributedJudgeProperties;
import com.sjdddd.sojbackend.distributed.dispatcher.DistributedJudgeDispatcher;
import com.sjdddd.sojbackend.distributed.registry.JudgeNodeRegistry;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBox;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBoxFactory;
import com.sjdddd.sojbackend.judge.codesandbox.DistributedCodeSandBox;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 带降级机制的分布式代码沙箱实现
 * 优先使用分布式判题节点，失败时自动降级到传统判题方式
 */
@Component
@Slf4j
@ConditionalOnProperty(prefix = "distributed.judge", name = "enabled", havingValue = "true")
public class FallbackSandBoxImpl implements DistributedCodeSandBox {

    @Resource
    private DistributedJudgeDispatcher distributedJudgeDispatcher;

    @Resource
    private JudgeNodeRegistry judgeNodeRegistry;

    @Resource
    private DistributedJudgeProperties distributedJudgeProperties;

    @Value("${codesandbox.type:remote}")
    private String fallbackType;

    @Override
    public ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest) {
        return executeCode(executeCodeRequest, null);
    }

    @Override
    public ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest, Long taskId) {
        return executeCode(executeCodeRequest, taskId, false);
    }

    @Override
    public ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest, Long taskId, boolean isContest) {
        if (executeCodeRequest == null) {
            return ExecuteCodeResponse.systemError("执行请求不能为空");
        }

        log.info("使用降级分布式判题，语言: {}，比赛判题: {}", executeCodeRequest.getLanguage(), isContest);

        if (hasAvailableNodes(executeCodeRequest.getLanguage())) {
            try {
                log.debug("尝试使用分布式判题节点");
                ExecuteCodeResponse response = distributedJudgeDispatcher.dispatch(executeCodeRequest, taskId, isContest);
                if (response != null && !response.isSystemError()) {
                    log.info("分布式判题成功，状态: {}", response.getStatus());
                    return response;
                }
                log.warn("分布式判题返回系统错误结果，准备降级");
            } catch (Exception e) {
                log.error("分布式判题执行异常，准备降级", e);
            }
        } else {
            log.warn("没有可用的分布式判题节点，直接降级");
        }

        boolean fallbackEnabled = distributedJudgeProperties == null || distributedJudgeProperties.isFallbackEnabled();
        if (fallbackEnabled) {
            return fallbackToTraditionalJudge(executeCodeRequest);
        } else {
            log.error("分布式判题失败且降级被禁用");
            return ExecuteCodeResponse.systemError("分布式判题不可用且降级被禁用");
        }
    }

    private boolean hasAvailableNodes(String language) {
        try {
            return !judgeNodeRegistry.getAvailableNodesByLanguage(language).isEmpty();
        } catch (Exception e) {
            log.warn("检查可用节点失败", e);
            return false;
        }
    }

    private ExecuteCodeResponse fallbackToTraditionalJudge(ExecuteCodeRequest executeCodeRequest) {
        try {
            String targetType = ("distributed".equals(fallbackType) || "distributed-pure".equals(fallbackType))
                    ? "remote" : fallbackType;
            log.info("降级到传统判题方式: {}", targetType);

            CodeSandBox fallbackSandBox = CodeSandBoxFactory.newInstance(targetType);
            if (fallbackSandBox == null) {
                log.error("无法创建降级沙箱: {}", targetType);
                return ExecuteCodeResponse.systemError("降级沙箱创建失败");
            }

            ExecuteCodeResponse response = fallbackSandBox.executeCode(executeCodeRequest);
            if (response != null) {
                log.info("传统判题完成，状态: {}", response.getStatus());
                if (response.getMessage() == null || response.getMessage().isEmpty()) {
                } else {
                }
            }
            return response;
        } catch (Exception e) {
            log.error("传统判题降级也失败了", e);
            return ExecuteCodeResponse.systemError("分布式和传统判题都失败了: " + e.getMessage());
        }
    }
}
