package com.sjdddd.sojbackend.distributed.strategy.impl;

import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * 一致性哈希负载均衡策略
 * 适用于需要会话保持的场景
 */
@Component("consistentHashStrategy")
@Slf4j
public class ConsistentHashStrategy implements LoadBalanceStrategy {

    private static final int VIRTUAL_NODES = 150;
    private record Ring(List<String> ids, java.util.NavigableMap<Long,String> values) {}
    private volatile Ring cachedRing;

    @Override
    public DistributedJudgeNode selectNode(List<DistributedJudgeNode> availableNodes, String language, Long taskId) {
        List<DistributedJudgeNode> healthyNodes = filterHealthyNodes(availableNodes);
        if (healthyNodes.isEmpty()) {
            return null;
        }
        if (healthyNodes.size() == 1) {
            return healthyNodes.get(0);
        }

        try {
            var ring = ringFor(healthyNodes);
            String requestKey = buildRequestKey(language, taskId);
            long requestHash = hash(requestKey);
            var entry=ring.ceilingEntry(requestHash);String selectedId=(entry!=null?entry:ring.firstEntry()).getValue();
            DistributedJudgeNode selectedNode=healthyNodes.stream().filter(n->n.getNodeId().equals(selectedId)).findFirst().orElseThrow();
            log.debug("一致性哈希策略选择节点: {} (请求key: {}, 哈希值: {})",
                    selectedNode != null ? selectedNode.getNodeId() : null, requestKey, requestHash);
            return selectedNode;
        } catch (Exception e) {
            log.error("一致性哈希策略执行失败，使用第一个健康节点", e);
            return healthyNodes.get(0);
        }
    }

    private synchronized java.util.NavigableMap<Long,String> ringFor(List<DistributedJudgeNode> nodes){
        var ids=nodes.stream().map(DistributedJudgeNode::getNodeId).sorted().toList();
        if(cachedRing==null || !cachedRing.ids().equals(ids)){
            java.util.NavigableMap<Long,String> ring=new TreeMap<>();
            for(String id:ids)for(int i=0;i<VIRTUAL_NODES;i++)ring.put(hash(id+"#"+i),id);
            cachedRing=new Ring(ids,java.util.Collections.unmodifiableNavigableMap(ring));
        }
        return cachedRing.values();
    }

    private String buildRequestKey(String language, Long taskId) {
        if (taskId != null) {
            return "task:" + taskId;
        }
        return "random:"+java.util.UUID.randomUUID();
    }

    private long hash(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            long hash = 0;
            for (int i = 0; i < 8; i++) {
                hash = (hash << 8) | (digest[i] & 0xFF);
            }
            return hash & Long.MAX_VALUE;
        } catch (NoSuchAlgorithmException e) {
            log.warn("MD5算法不可用，使用默认哈希算法");
            return input.hashCode() & Integer.MAX_VALUE;
        }
    }

    @Override
    public String getStrategyName() {
        return "consistentHash";
    }

    @Override
    public String getStrategyDescription() {
        return "一致性哈希策略 - 基于任务ID实现会话保持，适用于有状态的判题场景";
    }
}
