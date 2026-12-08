package com.sjdddd.sojbackend.distributed;

import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.model.enums.NodeStatusEnum;
import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategy;
import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategyRegistry;
import com.sjdddd.sojbackend.distributed.strategy.impl.ConsistentHashStrategy;
import com.sjdddd.sojbackend.distributed.strategy.impl.LeastConnectionsStrategy;
import com.sjdddd.sojbackend.distributed.strategy.impl.RandomStrategy;
import com.sjdddd.sojbackend.distributed.strategy.impl.ResponseTimeStrategy;
import com.sjdddd.sojbackend.distributed.strategy.impl.RoundRobinStrategy;
import com.sjdddd.sojbackend.distributed.strategy.impl.WeightedRoundRobinStrategy;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.concurrent.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.ValueOperations;
import static org.mockito.Mockito.*;

import static org.junit.jupiter.api.Assertions.*;

class LoadBalanceStrategyTest {

    private DistributedJudgeNode node(String id, int status, int weight) {
        DistributedJudgeNode n = new DistributedJudgeNode();
        n.setNodeId(id);
        n.setNodeName(id);
        n.setStatus(status);
        n.setWeight(weight);
        n.setMaxConcurrentTasks(10);
        return n;
    }

    @Test
    void registryRegistersAllSixStrategies() {
        List<LoadBalanceStrategy> all = List.of(
                new RoundRobinStrategy(),
                new WeightedRoundRobinStrategy(),
                new RandomStrategy(),
                new LeastConnectionsStrategy(),
                new ResponseTimeStrategy(),
                new ConsistentHashStrategy()
        );
        LoadBalanceStrategyRegistry registry = new LoadBalanceStrategyRegistry(all);
        assertEquals(6, registry.getAllStrategies().size());
        assertNotNull(registry.getStrategy("ROUND_ROBIN"));
        assertNotNull(registry.getStrategy("CONSISTENT_HASH"));
        assertNotNull(registry.getStrategy("RANDOM"));
    }

    @Test
    void strategiesIgnoreOfflineNodesAndConsistentHashIsDeterministic() {
        DistributedJudgeNode n1 = node("node-1", NodeStatusEnum.ONLINE.getValue(), 2);
        DistributedJudgeNode n2 = node("node-2", NodeStatusEnum.ONLINE.getValue(), 1);
        DistributedJudgeNode offline = node("node-off", NodeStatusEnum.OFFLINE.getValue(), 10);
        List<DistributedJudgeNode> nodes = List.of(n1, n2, offline);

        RoundRobinStrategy rr = new RoundRobinStrategy();
        DistributedJudgeNode first = rr.selectNode(nodes, "java", 1L);
        DistributedJudgeNode second = rr.selectNode(nodes, "java", 2L);
        assertNotNull(first);
        assertNotNull(second);
        assertNotEquals("node-off", first.getNodeId());
        assertNotEquals("node-off", second.getNodeId());
        assertNotEquals(first.getNodeId(), second.getNodeId());

        ConsistentHashStrategy hash = new ConsistentHashStrategy();
        DistributedJudgeNode h1 = hash.selectNode(nodes, "cpp", 999L);
        DistributedJudgeNode h2 = hash.selectNode(nodes, "cpp", 999L);
        assertNotNull(h1);
        assertEquals(h1.getNodeId(), h2.getNodeId());

        assertNull(rr.selectNode(List.of(offline), "java", 1L));
        assertNull(rr.selectNode(List.of(), "java", 1L));
    }

    @Test void allStrategiesHandleNullEmptyAndDisabledNodes() {
        for (var strategy : List.<LoadBalanceStrategy>of(new RoundRobinStrategy(), new WeightedRoundRobinStrategy(),
                new LeastConnectionsStrategy(), new ResponseTimeStrategy(), new RandomStrategy(), new ConsistentHashStrategy())) {
            assertNull(strategy.selectNode(null, "c", null));
            assertNull(strategy.selectNode(List.of(), "c", null));
            assertNull(strategy.selectNode(List.of(node("off",0,1),node("error",2,1),node("disabled",3,1)),"c",null));
        }
    }

    @Test void roundRobinRemainsBalancedUnderConcurrency() throws Exception {
        var strategy = new RoundRobinStrategy();
        var nodes = List.of(node("a",1,1),node("b",1,1),node("c",1,1));
        var counts = new ConcurrentHashMap<String,java.util.concurrent.atomic.AtomicInteger>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var tasks = new ArrayList<Future<?>>();
            for (int i=0;i<3000;i++) tasks.add(executor.submit(() -> counts.computeIfAbsent(
                    strategy.selectNode(nodes,"c",null).getNodeId(),k->new java.util.concurrent.atomic.AtomicInteger()).incrementAndGet()));
            for (var task:tasks) task.get();
        }
        assertEquals(3,counts.size());
        counts.values().forEach(value -> assertEquals(1000,value.get()));
    }

    @Test void weightedRoundRobinHonorsWeightsAndRecoversAfterLoadDrops() {
        var nodes=List.of(node("a",1,5),node("b",1,1));
        var strategy = new WeightedRoundRobinStrategy();
        int a=0;
        for(int i=0;i<600;i++) if("a".equals(strategy.selectNode(nodes,"c",null).getNodeId())) a++;
        assertEquals(500,a);
        var redis=mock(StringRedisTemplate.class);
        HashOperations<String,Object,Object> hashes=mock(HashOperations.class);
        when(redis.opsForHash()).thenReturn(hashes);
        when(hashes.entries("distributed:node:monitor:a")).thenReturn(Map.of("cpuUsage","100","memoryUsage","100","diskUsage","100"));
        when(hashes.entries("distributed:node:monitor:b")).thenReturn(Map.of());
        strategy=new WeightedRoundRobinStrategy(redis);
        a=0;
        for(int i=0;i<200;i++) if("a".equals(strategy.selectNode(nodes,"c",null).getNodeId())) a++;
        assertTrue(a<20,"高负载应降权");
        when(hashes.entries("distributed:node:monitor:a")).thenReturn(Map.of());
        a=0;
        for(int i=0;i<600;i++) if("a".equals(strategy.selectNode(nodes,"c",null).getNodeId())) a++;
        assertTrue(a>=499 && a<=501,"负载恢复后不能永久锁死权重");
    }

    @Test void leastConnectionsReadsReservationsEvenWithoutMonitor() {
        var redis=mock(StringRedisTemplate.class);
        HashOperations<String,Object,Object> hashes=mock(HashOperations.class);
        ValueOperations<String,String> values=mock(ValueOperations.class);
        when(redis.opsForHash()).thenReturn(hashes); when(redis.opsForValue()).thenReturn(values);
        when(values.get("distributed:node:activeConnections:a")).thenReturn("9");
        when(values.get("distributed:node:activeConnections:b")).thenReturn("1");
        var strategy=new LeastConnectionsStrategy(redis);
        var nodes=List.of(node("a",1,1),node("b",1,1));
        assertEquals("b",strategy.selectNode(nodes,"c",null).getNodeId());
        when(hashes.get("distributed:node:monitor:b","activeTasks")).thenReturn("10");
        assertEquals("a",strategy.selectNode(nodes,"c",null).getNodeId());
    }

    @Test void responseTimeSelectsFastestAndHandlesInvalidMetrics() {
        var redis=mock(StringRedisTemplate.class);
        HashOperations<String,Object,Object> hashes=mock(HashOperations.class);
        when(redis.opsForHash()).thenReturn(hashes);
        when(hashes.get("distributed:node:monitor:a","avgResponseTime")).thenReturn("100");
        when(hashes.get("distributed:node:monitor:b","avgResponseTime")).thenReturn("10");
        var nodes=List.of(node("a",1,1),node("b",1,1));
        var strategy=new ResponseTimeStrategy(redis);
        assertEquals("b",strategy.selectNode(nodes,"c",null).getNodeId());
        when(hashes.get("distributed:node:monitor:a","avgResponseTime")).thenReturn("NaN");
        when(hashes.get("distributed:node:monitor:b","avgResponseTime")).thenReturn("Infinity");
        assertNotNull(strategy.selectNode(nodes,"c",null));
    }

    @Test void randomAndTiedStrategiesDoNotAlwaysSelectFirstNode() {
        var nodes=List.of(node("a",1,1),node("b",1,1));
        for(var strategy:List.<LoadBalanceStrategy>of(new RandomStrategy(),new LeastConnectionsStrategy(),new ResponseTimeStrategy())) {
            var selected=new HashSet<String>();
            for(int i=0;i<200;i++) selected.add(strategy.selectNode(nodes,"c",null).getNodeId());
            assertEquals(Set.of("a","b"),selected);
        }
    }

    @Test void consistentHashSurvivesReorderingAndRemovalAndSpreadsNullTaskIds() {
        var nodes=List.of(node("a",1,1),node("b",1,1),node("c",1,1));
        var hash=new ConsistentHashStrategy();
        var target=hash.selectNode(nodes,"java",9007199254740993L).getNodeId();
        assertEquals(target,hash.selectNode(List.of(nodes.get(2),nodes.get(1),nodes.get(0)),"cpp",9007199254740993L).getNodeId());
        var survivors=nodes.stream().filter(n->!n.getNodeId().equals(target)).toList();
        assertNotEquals(target,hash.selectNode(survivors,"java",9007199254740993L).getNodeId());
        var selected=new HashSet<String>();
        for(int i=0;i<200;i++) selected.add(hash.selectNode(nodes,"java",null).getNodeId());
        assertEquals(3,selected.size());
    }
}
