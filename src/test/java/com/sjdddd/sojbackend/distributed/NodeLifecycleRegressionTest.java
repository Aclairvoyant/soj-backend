package com.sjdddd.sojbackend.distributed;

import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.api.naming.pojo.Instance;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.sjdddd.sojbackend.distributed.client.RemoteJudgeClient;
import com.sjdddd.sojbackend.distributed.config.DistributedJudgeProperties;
import com.sjdddd.sojbackend.distributed.model.dto.NodeRegisterRequest;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.model.enums.NodeStatusEnum;
import com.sjdddd.sojbackend.distributed.registry.JudgeNodeRegistry;
import com.sjdddd.sojbackend.distributed.service.DistributedJudgeNodeService;
import com.sjdddd.sojbackend.distributed.service.DistributedSystemAlertService;
import com.sjdddd.sojbackend.distributed.service.impl.DistributedJudgeNodeServiceImpl;
import com.sjdddd.sojbackend.distributed.service.impl.DistributedJudgeTaskServiceImpl;
import com.sjdddd.sojbackend.mapper.DistributedJudgeNodeMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NodeLifecycleRegressionTest {

    @BeforeAll
    static void initMetadata() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "node-lifecycle-test");
        TableInfoHelper.initTableInfo(assistant, DistributedJudgeNode.class);
    }

    @Test
    void nacosSyncPreservesAdminEditsAndHandlesBadMetadataPerInstance() throws Exception {
        var namingService = mock(NamingService.class);
        var nodeService = mock(DistributedJudgeNodeService.class);
        var nodeMapper = mock(DistributedJudgeNodeMapper.class);
        var redis = mock(StringRedisTemplate.class);
        var client = mock(RemoteJudgeClient.class);
        var alerts = mock(DistributedSystemAlertService.class);

        Instance existingInst = new Instance();
        existingInst.setIp("10.0.0.1");
        existingInst.setPort(8090);
        existingInst.setEnabled(true);
        existingInst.setHealthy(true);
        existingInst.setMetadata(Map.of(
                "node-id", "judge-node-1",
                "weight", "100",
                "max-concurrent-tasks", "50",
                "supported-languages", "java,cpp"
        ));

        Instance badMetaFreshInst = new Instance();
        badMetaFreshInst.setIp("10.0.0.2");
        badMetaFreshInst.setPort(8091);
        badMetaFreshInst.setEnabled(true);
        badMetaFreshInst.setHealthy(true);
        badMetaFreshInst.setMetadata(Map.of(
                "node-id", "judge-node-2",
                "weight", "not-a-number",
                "max-concurrent-tasks", "-5",
                "supported-languages", "java,python3,c++"
        ));

        DistributedJudgeNode adminEdited = new DistributedJudgeNode();
        adminEdited.setId(1L);
        adminEdited.setNodeId("judge-node-1");
        adminEdited.setIpAddress("10.0.0.1");
        adminEdited.setPort(8090);
        adminEdited.setStatus(NodeStatusEnum.ONLINE.getValue());
        adminEdited.setWeight(250);
        adminEdited.setMaxConcurrentTasks(80);
        adminEdited.setSupportedLanguages("[\"java\"]");

        when(namingService.selectInstances("soj-judge-node", "JUDGE_GROUP", true))
                .thenReturn(List.of(existingInst, badMetaFreshInst));
        when(nodeService.getOne(any())).thenReturn(adminEdited, (DistributedJudgeNode) null);
        when(nodeMapper.countDeleted("judge-node-2")).thenReturn(0);
        when(client.checkHealth(any())).thenReturn(true);
        when(nodeService.getOnlineNodes()).thenReturn(List.of(adminEdited));

        var registry = new JudgeNodeRegistry();
        ReflectionTestUtils.setField(registry, "namingService", namingService);
        ReflectionTestUtils.setField(registry, "distributedJudgeNodeService", nodeService);
        ReflectionTestUtils.setField(registry, "nodeMapper", nodeMapper);
        ReflectionTestUtils.setField(registry, "stringRedisTemplate", redis);
        ReflectionTestUtils.setField(registry, "properties", new DistributedJudgeProperties());
        ReflectionTestUtils.setField(registry, "remoteJudgeClient", client);
        ReflectionTestUtils.setField(registry, "alerts", alerts);

        registry.syncServicesFromNacos();

        verify(nodeService, never()).updateById(any());
        assertEquals(250, adminEdited.getWeight());
        assertEquals(80, adminEdited.getMaxConcurrentTasks());
        assertEquals("[\"java\"]", adminEdited.getSupportedLanguages());

        var savedCaptor = ArgumentCaptor.forClass(DistributedJudgeNode.class);
        verify(nodeService).save(savedCaptor.capture());
        DistributedJudgeNode saved = savedCaptor.getValue();
        assertEquals("judge-node-2", saved.getNodeId());
        assertEquals(100, saved.getWeight());
        assertEquals(50, saved.getMaxConcurrentTasks());
        assertEquals(NodeStatusEnum.ONLINE.getValue(), saved.getStatus());
        assertEquals("[\"java\",\"python\",\"cpp\"]", saved.getSupportedLanguages());
    }

    @Test
    void registerNodeResetsStatusToOnlineWhenRestoringSoftDeletedErrorOrDisabledNode() {
        var mapper = mock(DistributedJudgeNodeMapper.class);
        var redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);

        var service = spy(new DistributedJudgeNodeServiceImpl());
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
        ReflectionTestUtils.setField(service, "stringRedisTemplate", redis);
        ReflectionTestUtils.setField(service, "objectMapper", new ObjectMapper());

        DistributedJudgeNode restoredDisabled = new DistributedJudgeNode();
        restoredDisabled.setId(99L);
        restoredDisabled.setNodeId("judge-node-x");
        restoredDisabled.setStatus(NodeStatusEnum.DISABLED.getValue());

        when(mapper.restoreDeleted("judge-node-x")).thenReturn(1);
        doReturn(restoredDisabled).when(service).getOne(any());
        doReturn(true).when(service).updateById(any());

        var req = new NodeRegisterRequest();
        req.setNodeId("judge-node-x");
        req.setNodeName("Restored Node");
        req.setIpAddress("127.0.0.1");
        req.setPort(8090);
        req.setWeight(100);
        req.setMaxConcurrentTasks(50);

        long id = service.registerNode(req);
        assertEquals(99L, id);
        assertEquals(NodeStatusEnum.ONLINE.getValue(), restoredDisabled.getStatus());
    }

    @Test
    void taskServiceFallsBackToFreshHeartbeatWhenMonitorKeyAbsent() {
        var redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        HashOperations<String, Object, Object> hashOps = mock(HashOperations.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redis.opsForHash()).thenReturn(hashOps);
        when(redis.opsForValue()).thenReturn(valueOps);
        when(hashOps.get(anyString(), any())).thenReturn(null);

        var taskService = new DistributedJudgeTaskServiceImpl();
        ReflectionTestUtils.setField(taskService, "stringRedisTemplate", redis);

        DistributedJudgeNode node = new DistributedJudgeNode();
        node.setNodeId("manual-node-1");
        node.setStatus(NodeStatusEnum.ONLINE.getValue());
        node.setMaxConcurrentTasks(50);

        when(valueOps.get("distributed:node:heartbeat:manual-node-1"))
                .thenReturn(String.valueOf(System.currentTimeMillis()));
        assertTrue(taskService.isNodeAvailable(node));

        when(valueOps.get("distributed:node:heartbeat:manual-node-1"))
                .thenReturn(String.valueOf(System.currentTimeMillis() - 120_000L));
        assertFalse(taskService.isNodeAvailable(node));

        when(valueOps.get("distributed:node:heartbeat:manual-node-1")).thenReturn(null);
        assertFalse(taskService.isNodeAvailable(node));
    }
}
