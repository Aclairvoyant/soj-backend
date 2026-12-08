package com.sjdddd.sojbackend.distributed.service.impl;

import com.sjdddd.sojbackend.distributed.client.RemoteJudgeClient;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.model.enums.NodeStatusEnum;
import com.sjdddd.sojbackend.distributed.service.DistributedJudgeTaskService;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;

/**
 * 分布式判题任务服务实现
 */
@Service
@Slf4j
public class DistributedJudgeTaskServiceImpl implements DistributedJudgeTaskService {

    private static final String NODE_MONITOR_KEY_PREFIX = "distributed:node:monitor:";

    /**
     * 原子递减活跃任务数：仅当键与字段存在且大于 0 时递减，避免盲目覆写 sandbox 上报的 activeTasks 或产生负数
     */
    public static final DefaultRedisScript<Long> ACQUIRE = new DefaultRedisScript<>(
        "local n=tonumber(redis.call('GET',KEYS[1]) or '0'); if n>=tonumber(ARGV[1]) then return 0 end; redis.call('INCR',KEYS[1]); redis.call('EXPIRE',KEYS[1],ARGV[2]); return 1", Long.class);
    public static final DefaultRedisScript<Long> RELEASE = new DefaultRedisScript<>(
        "local n=tonumber(redis.call('GET',KEYS[1]) or '0'); if n>0 then return redis.call('DECR',KEYS[1]) end; return 0", Long.class);

    @Resource
    private RemoteJudgeClient remoteJudgeClient;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public ExecuteCodeResponse executeTask(DistributedJudgeNode node, ExecuteCodeRequest request) {
        if (!isNodeAvailable(node)) {
            log.warn("节点 {} 不可用，跳过执行", node != null ? node.getNodeId() : "null");
            return ExecuteCodeResponse.systemError("判题节点不可用");
        }

        boolean incremented = false;
        try {
            log.info("开始在节点 {} 执行判题任务，语言: {}", node.getNodeId(), request.getLanguage());
            incremented = Long.valueOf(1).equals(stringRedisTemplate.execute(ACQUIRE,
                    Collections.singletonList("distributed:node:activeConnections:" + node.getNodeId()),
                    String.valueOf(node.getMaxConcurrentTasks() != null ? node.getMaxConcurrentTasks() : 50), "600"));
            if (!incremented) return ExecuteCodeResponse.systemError("节点并发配额已满");

            ExecuteCodeResponse response = remoteJudgeClient.executeCode(node, request);
            if (response != null) {
                log.info("节点 {} 判题任务完成，状态: {}", node.getNodeId(), response.getStatus());
                return response;
            }

            log.error("节点 {} 返回空结果", node.getNodeId());
            return ExecuteCodeResponse.systemError("节点返回空结果");
        } catch (Exception e) {
            log.error("节点 {} 执行判题任务失败", node.getNodeId(), e);
            return ExecuteCodeResponse.systemError("节点执行异常: " + e.getMessage());
        } finally {
            if (incremented) {
                decrementActiveTaskCount(node.getNodeId());
            }
        }
    }

    @Override
    public boolean isNodeAvailable(DistributedJudgeNode node) {
        if (node == null) {
            return false;
        }
        if (!NodeStatusEnum.ONLINE.getValue().equals(node.getStatus())) {
            return false;
        }
        NodeLoadInfo loadInfo = getNodeLoad(node.getNodeId());
        if (loadInfo == null) {
            // 未开启监控上报的手工节点允许凭有效心跳参与调度；若心跳也缺失/过期则判定不可用
            String heartbeat = stringRedisTemplate.opsForValue().get("distributed:node:heartbeat:" + node.getNodeId());
            if (heartbeat == null) {
                return false;
            }
            try {
                return System.currentTimeMillis() - Long.parseLong(heartbeat) <= 60000L;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        if (System.currentTimeMillis() - loadInfo.getLastUpdate() > 120000L) {
            return false;
        }
        int maxTasks = node.getMaxConcurrentTasks() != null ? node.getMaxConcurrentTasks() : 50;
        if (loadInfo.getActiveTasks() >= maxTasks) {
            log.debug("节点 {} 已达到最大并发任务数 ({}/{})", node.getNodeId(), loadInfo.getActiveTasks(), maxTasks);
            return false;
        }
        return true;
    }

    @Override
    public NodeLoadInfo getNodeLoad(String nodeId) {
        try {
            String monitorKey = NODE_MONITOR_KEY_PREFIX + nodeId;

            Object cpuUsageObj = stringRedisTemplate.opsForHash().get(monitorKey, "cpuUsage");
            Object memUsageObj = stringRedisTemplate.opsForHash().get(monitorKey, "memoryUsage");
            Object diskUsageObj = stringRedisTemplate.opsForHash().get(monitorKey, "diskUsage");
            Object activeTasksObj = stringRedisTemplate.opsForHash().get(monitorKey, "activeTasks");

            // 对齐 soj-sandbox：优先读取 lastUpdate，不存在时回退读取 timestamp
            Object lastUpdateObj = stringRedisTemplate.opsForHash().get(monitorKey, "lastUpdate");
            if (lastUpdateObj == null) {
                lastUpdateObj = stringRedisTemplate.opsForHash().get(monitorKey, "timestamp");
            }

            if (lastUpdateObj == null) {
                return null;
            }

            NodeLoadInfo loadInfo = new NodeLoadInfo();
            loadInfo.setCpuUsage(cpuUsageObj != null ? Double.parseDouble(cpuUsageObj.toString()) : 0.0);
            loadInfo.setMemoryUsage(memUsageObj != null ? Double.parseDouble(memUsageObj.toString()) : 0.0);
            loadInfo.setDiskUsage(diskUsageObj != null ? Double.parseDouble(diskUsageObj.toString()) : 0.0);
            loadInfo.setActiveTasks(activeTasksObj != null ? Integer.parseInt(activeTasksObj.toString()) : 0);
            loadInfo.setLastUpdate(Long.parseLong(lastUpdateObj.toString()));

            return loadInfo;
        } catch (Exception e) {
            log.error("获取节点 {} 负载信息失败", nodeId, e);
            return null;
        }
    }

    private void decrementActiveTaskCount(String nodeId) {
        try {
            stringRedisTemplate.execute(RELEASE, Collections.singletonList("distributed:node:activeConnections:" + nodeId));
        } catch (Exception e) { log.warn("释放节点配额失败: {}", nodeId, e); }
    }
}
