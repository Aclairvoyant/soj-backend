package com.sjdddd.sojbackend.distributed.registry;

import cn.hutool.json.JSONUtil;
import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.api.naming.pojo.Instance;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.sjdddd.sojbackend.distributed.client.RemoteJudgeClient;
import com.sjdddd.sojbackend.distributed.config.DistributedJudgeProperties;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.model.enums.NodeStatusEnum;
import com.sjdddd.sojbackend.distributed.service.DistributedJudgeNodeService;
import com.sjdddd.sojbackend.distributed.service.DistributedSystemAlertService;
import com.sjdddd.sojbackend.distributed.service.impl.DistributedJudgeNodeServiceImpl;
import com.sjdddd.sojbackend.mapper.DistributedJudgeNodeMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Component
@Slf4j
@ConditionalOnProperty(prefix = "distributed.judge", name = "enabled", havingValue = "true")
public class JudgeNodeRegistry {

    private static final String JUDGE_NODE_SERVICE_NAME = "soj-judge-node";
    private static final String AUTO_DESCRIPTION = "通过Nacos自动发现的判题节点";
    private static final String HEARTBEAT_PREFIX = "distributed:node:heartbeat:";
    private static final String STATUS_PREFIX = "distributed:node:status:";

    @Autowired(required = false)
    private NamingService namingService;

    @Resource
    private DistributedJudgeNodeService distributedJudgeNodeService;

    @Resource
    private DistributedJudgeNodeMapper nodeMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private DistributedJudgeProperties properties;

    @Resource
    private RemoteJudgeClient remoteJudgeClient;

    @Resource
    private DistributedSystemAlertService alerts;

    @Value("${distributed.judge.nacos.group:JUDGE_GROUP}")
    private String judgeGroup = "JUDGE_GROUP";

    public List<DistributedJudgeNode> getAvailableNodes() {
        return distributedJudgeNodeService.getOnlineNodes();
    }

    public List<DistributedJudgeNode> getAvailableNodesByLanguage(String language) {
        return distributedJudgeNodeService.getOnlineNodesByLanguage(language);
    }

    @Scheduled(fixedDelayString = "${distributed.judge.health-check-interval:10}000")
    public void checkNodeHealth() {
        for (DistributedJudgeNode node : getAvailableNodes()) {
            try {
                String heartbeat = stringRedisTemplate.opsForValue().get(HEARTBEAT_PREFIX + node.getNodeId());
                boolean healthy = heartbeat != null
                        && System.currentTimeMillis() - Long.parseLong(heartbeat) <= properties.getHeartbeatTimeout() * 1000L;
                String failureKey = HEARTBEAT_PREFIX + node.getNodeId() + ":failures";
                if (healthy) {
                    stringRedisTemplate.delete(failureKey);
                    continue;
                }
                Long failures = stringRedisTemplate.opsForValue().increment(failureKey);
                stringRedisTemplate.expire(failureKey, 5, TimeUnit.MINUTES);
                if (failures != null && failures >= 3) {
                    markUnhealthy(node, "节点心跳超时");
                }
            } catch (Exception e) {
                log.warn("节点心跳检查失败: {}", node.getNodeId(), e);
            }
        }
    }

    public void markUnhealthy(DistributedJudgeNode node, String reason) {
        boolean changed = distributedJudgeNodeService.update(new LambdaUpdateWrapper<DistributedJudgeNode>()
                .eq(DistributedJudgeNode::getId, node.getId())
                .eq(DistributedJudgeNode::getStatus, NodeStatusEnum.ONLINE.getValue())
                .set(DistributedJudgeNode::getStatus, NodeStatusEnum.ERROR.getValue()));
        if (changed) {
            stringRedisTemplate.opsForValue().set(STATUS_PREFIX + node.getNodeId(), "error", Duration.ofSeconds(60));
            alerts.createAlert("NODE_ERROR", 3, node.getNodeId(), "判题节点异常", reason);
        }
    }

    @Scheduled(fixedDelay = 20000)
    public void syncServicesFromNacos() {
        if (namingService == null) {
            return;
        }
        try {
            List<Instance> instances = namingService.selectInstances(JUDGE_NODE_SERVICE_NAME, judgeGroup, true);
            Set<String> discovered = new HashSet<>();
            for (Instance instance : instances) {
                if (instance == null || !instance.isEnabled() || !instance.isHealthy()) {
                    continue;
                }
                try {
                    Map<String, String> metadata = instance.getMetadata() != null ? instance.getMetadata() : Map.of();
                    String id = metadata.getOrDefault("node-id", instance.getIp() + ":" + instance.getPort());
                    discovered.add(id);

                    DistributedJudgeNode node = distributedJudgeNodeService.getOne(
                            new QueryWrapper<DistributedJudgeNode>().eq("nodeId", id));
                    if (node == null && nodeMapper.countDeleted(id) > 0) {
                        continue;
                    }

                    boolean fresh = (node == null);
                    boolean changed = false;
                    if (fresh) {
                        node = new DistributedJudgeNode();
                        node.setNodeId(id);
                        node.setNodeName(id);
                        node.setDescription(AUTO_DESCRIPTION);
                        node.setRegisterTime(new Date());
                        node.setStatus(NodeStatusEnum.OFFLINE.getValue());
                        node.setIpAddress(instance.getIp());
                        node.setPort(instance.getPort());
                        node.setWeight(parsePositiveInt(metadata.get("weight"), 100));
                        node.setMaxConcurrentTasks(parsePositiveInt(metadata.get("max-concurrent-tasks"), 50));
                        String languages = metadata.getOrDefault("supported-languages", "java,cpp,c,python,go");
                        node.setSupportedLanguages(JSONUtil.toJsonStr(
                                Arrays.stream(languages.split(","))
                                        .filter(s -> s != null && !s.isBlank())
                                        .map(DistributedJudgeNodeServiceImpl::normalizeLanguage)
                                        .distinct()
                                        .toList()));
                    } else {
                        // 仅同步网络端点变化，保留管理员在控制台修改的权重/并发数/语言配置
                        if (!Objects.equals(node.getIpAddress(), instance.getIp())) {
                            node.setIpAddress(instance.getIp());
                            changed = true;
                        }
                        if (!Objects.equals(node.getPort(), instance.getPort())) {
                            node.setPort(instance.getPort());
                            changed = true;
                        }
                    }

                    // Nacos 成员状态不伪造沙箱 Redis 心跳，仅通过主动健康探测将离线节点置为在线
                    if (NodeStatusEnum.OFFLINE.getValue().equals(node.getStatus()) && remoteJudgeClient.checkHealth(node)) {
                        node.setStatus(NodeStatusEnum.ONLINE.getValue());
                        if (fresh) {
                            node.setLastHeartBeat(new Date());
                        }
                        changed = true;
                    }

                    if (fresh) {
                        distributedJudgeNodeService.save(node);
                    } else if (changed) {
                        distributedJudgeNodeService.updateById(node);
                    }
                } catch (Exception instanceError) {
                    log.warn("同步单个 Nacos 实例失败: {}:{}", instance.getIp(), instance.getPort(), instanceError);
                }
            }

            for (DistributedJudgeNode node : getAvailableNodes()) {
                if (AUTO_DESCRIPTION.equals(node.getDescription()) && !discovered.contains(node.getNodeId())) {
                    markUnhealthy(node, "Nacos 实例不健康或已注销");
                }
            }
        } catch (Exception e) {
            log.error("Nacos 节点同步失败", e);
        }
    }

    public boolean recoverErrorNode(String id) {
        DistributedJudgeNode node = distributedJudgeNodeService.getOne(
                new QueryWrapper<DistributedJudgeNode>().eq("nodeId", id));
        if (node == null
                || !NodeStatusEnum.ERROR.getValue().equals(node.getStatus())
                || !remoteJudgeClient.checkHealth(node)) {
            return false;
        }
        node.setStatus(NodeStatusEnum.ONLINE.getValue());
        node.setLastHeartBeat(new Date());
        if (!distributedJudgeNodeService.updateById(node)) {
            return false;
        }
        stringRedisTemplate.delete(HEARTBEAT_PREFIX + id + ":failures");
        stringRedisTemplate.opsForValue().set(
                HEARTBEAT_PREFIX + id,
                String.valueOf(System.currentTimeMillis()),
                Duration.ofSeconds(properties.getHeartbeatTimeout() * 2L));
        return true;
    }

    private static int parsePositiveInt(String raw, int fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            return parsed > 0 ? parsed : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
