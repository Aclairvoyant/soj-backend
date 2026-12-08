package com.sjdddd.sojbackend.distributed.health;

import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.registry.JudgeNodeRegistry;
import com.sjdddd.sojbackend.distributed.service.DistributedJudgeNodeService;
import com.sjdddd.sojbackend.distributed.service.ConfigDrivenStrategyManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import java.util.List;

/**
 * 分布式判题健康检查器
 * 在应用启动时检查分布式判题节点的可用性
 */
@Component
@Slf4j
@ConditionalOnProperty(prefix = "distributed.judge", name = "enabled", havingValue = "true")
public class DistributedJudgeHealthChecker {

    @Resource private com.sjdddd.sojbackend.distributed.client.RemoteJudgeClient remoteJudgeClient;

    @Resource
    private JudgeNodeRegistry judgeNodeRegistry;

    @Resource
    private DistributedJudgeNodeService distributedJudgeNodeService;

    @Resource
    private ConfigDrivenStrategyManager configStrategyManager;

    /**
     * 应用启动时检查分布式判题系统健康状态
     */
    @PostConstruct
    public void checkHealthOnStartup() {
        try {
            log.info("开始检查分布式判题系统健康状态...");

            // 检查是否有在线节点
            List<DistributedJudgeNode> onlineNodes = distributedJudgeNodeService.getOnlineNodes();

            if (onlineNodes.isEmpty()) {
                log.warn("⚠️  当前没有在线的分布式判题节点");
                log.warn("⚠️  分布式判题将使用降级机制，回退到传统判题方式");
                log.info("💡 提示：请确保分布式判题节点正常运行并注册到系统中");
            } else {
                log.info("✅ 发现 {} 个在线的分布式判题节点", onlineNodes.size());

                // 记录每个节点的基本信息
                onlineNodes.forEach(node -> {
                    log.info("📍 节点: {} ({}:{}) - 权重: {} - 最大并发: {}",
                            node.getNodeId(),
                            node.getIpAddress(),
                            node.getPort(),
                            node.getWeight(),
                            node.getMaxConcurrentTasks());
                });
            }

            // 检查各种编程语言的支持情况
            checkLanguageSupport();

            log.info("分布式判题系统健康检查完成");

        } catch (Exception e) {
            log.error("分布式判题系统健康检查失败", e);
            log.warn("⚠️  分布式判题可能不可用，将使用降级机制");
        }
    }

    /**
     * 检查各种编程语言的支持情况
     */
    private void checkLanguageSupport() {
        String[] languages = {"java", "cpp", "c", "python", "go"};

        log.info("检查编程语言支持情况:");
        for (String language : languages) {
            try {
                List<DistributedJudgeNode> supportedNodes = distributedJudgeNodeService.getOnlineNodesByLanguage(language);
                if (supportedNodes.isEmpty()) {
                    log.warn("  ❌ {}: 没有支持的节点", language.toUpperCase());
                } else {
                    log.info("  ✅ {}: {} 个节点支持", language.toUpperCase(), supportedNodes.size());
                }
            } catch (Exception e) {
                log.warn("  ❓ {}: 检查失败 - {}", language.toUpperCase(), e.getMessage());
            }
        }
    }

    /**
     * 提供运行时健康检查方法
     */
    public boolean isDistributedJudgeHealthy() {
        try {
            List<DistributedJudgeNode> onlineNodes = distributedJudgeNodeService.getOnlineNodes();
            return !onlineNodes.isEmpty();
        } catch (Exception e) {
            log.debug("分布式判题健康检查异常", e);
            return false;
        }
    }

    /**
     * 检查指定语言是否有可用节点
     */
    public boolean hasAvailableNodesForLanguage(String language) {
        try {
            List<DistributedJudgeNode> nodes = distributedJudgeNodeService.getOnlineNodesByLanguage(language);
            return !nodes.isEmpty();
        } catch (Exception e) {
            log.debug("检查语言 {} 的节点可用性失败", language, e);
            return false;
        }
    }

    /**
     * 基于数据库配置的定时健康检查
     * 默认每60秒执行一次（可通过配置调整）
     */
    @Scheduled(fixedRate = 60000)
    public void scheduledHealthCheck() {
        try {
            // 检查监控功能是否启用
            if (!configStrategyManager.isMonitoringEnabled()) {
                log.debug("监控功能未启用，跳过定时健康检查");
                return;
            }

            log.debug("开始执行定时健康检查...");

            // 检查节点在线状态
            List<DistributedJudgeNode> onlineNodes = distributedJudgeNodeService.getOnlineNodes();
            
            if (onlineNodes.isEmpty()) {
                log.warn("定时健康检查：当前没有在线的分布式判题节点");
            } else {
                log.debug("定时健康检查：发现 {} 个在线节点", onlineNodes.size());
                
                // 检查每个节点的健康状态
                for (DistributedJudgeNode node : onlineNodes) {
                    checkIndividualNodeHealth(node);
                }
            }

            log.debug("定时健康检查完成");

        } catch (Exception e) {
            log.error("定时健康检查执行失败", e);
        }
    }

    /**
     * 检查单个节点的健康状态
     */
    private void checkIndividualNodeHealth(DistributedJudgeNode node) {
        try {
            String nodeId = node.getNodeId();
            
            // 通过检查节点状态来判断健康状态
            boolean isHealthy = remoteJudgeClient.checkHealth(node); // 1表示在线状态
            
            if (!isHealthy) {
                log.warn("节点 {} 健康检查失败，当前状态: {}", nodeId, node.getStatus());
                judgeNodeRegistry.markUnhealthy(node,"HTTP 探活失败");
            } else {
                log.debug("节点 {} 健康检查通过", nodeId);
            }
            
        } catch (Exception e) {
            log.warn("检查节点 {} 健康状态失败", node.getNodeId(), e);
        }
    }
}
