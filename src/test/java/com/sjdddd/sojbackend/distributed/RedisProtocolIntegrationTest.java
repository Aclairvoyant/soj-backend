package com.sjdddd.sojbackend.distributed;
import com.sjdddd.sojbackend.distributed.service.impl.DistributedJudgeTaskServiceImpl;
import com.sjdddd.sojbackend.distributed.service.impl.DistributedNodeMonitorServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="REDIS_TEST_PORT", matches="[0-9]+")
class RedisProtocolIntegrationTest {
 @Test void utf8TelemetryAndAtomicReservations() {
  var factory=new LettuceConnectionFactory("127.0.0.1",Integer.parseInt(System.getenv("REDIS_TEST_PORT")));factory.afterPropertiesSet();factory.start();
  var sender=new StringRedisTemplate(factory);var receiver=new StringRedisTemplate(factory);
  String node="test-"+UUID.randomUUID(), monitor="distributed:node:monitor:"+node, quota="distributed:node:activeConnections:"+node;
  try {
   sender.opsForHash().putAll(monitor,Map.of("nodeId",node,"activeTasks","0","avgResponseTime","123"));
   sender.opsForValue().set("distributed:node:heartbeat:"+node,"1000");
   var service=new DistributedNodeMonitorServiceImpl();ReflectionTestUtils.setField(service,"stringRedisTemplate",receiver);
   assertEquals(node,service.getRealtimeMonitorData(node).get("nodeId"));
   assertEquals(1L,receiver.opsForHash().increment(monitor,"activeTasks",1));
   assertEquals(1L,receiver.execute(DistributedJudgeTaskServiceImpl.ACQUIRE,List.of(quota),"1","600"));
   assertEquals(0L,receiver.execute(DistributedJudgeTaskServiceImpl.ACQUIRE,List.of(quota),"1","600"));
   assertEquals(0L,sender.execute(DistributedJudgeTaskServiceImpl.RELEASE,List.of(quota)));
   assertEquals(0L,sender.execute(DistributedJudgeTaskServiceImpl.RELEASE,List.of(quota)));
   assertEquals("0",receiver.opsForValue().get(quota));
  } finally {receiver.delete(List.of(monitor,quota,"distributed:node:heartbeat:"+node));factory.destroy();}
 }
}
