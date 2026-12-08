package com.sjdddd.sojbackend.controller;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import javax.sql.DataSource;
import java.sql.Connection;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class HealthControllerTest {
 @Test void healthyDependenciesReturn200() throws Exception {
  var ds=mock(DataSource.class);var c=mock(Connection.class);var redis=mock(StringRedisTemplate.class);
  when(ds.getConnection()).thenReturn(c);when(c.isValid(2)).thenReturn(true);when(redis.execute(any(RedisCallback.class))).thenReturn("PONG");
  var response=new HealthController(ds,redis).health();assertEquals(200,response.getStatusCode().value());assertEquals(200,response.getBody().getCode());verify(c).close();
 }
 @Test void databaseFailureReturns503() throws Exception {
  var ds=mock(DataSource.class);when(ds.getConnection()).thenThrow(new java.sql.SQLException("offline"));
  assertEquals(503,new HealthController(ds,mock(StringRedisTemplate.class)).health().getStatusCode().value());
 }
 @Test void redisFailureReturns503AndClosesSqlConnection() throws Exception {
  var ds=mock(DataSource.class);var c=mock(Connection.class);var redis=mock(StringRedisTemplate.class);
  when(ds.getConnection()).thenReturn(c);when(c.isValid(2)).thenReturn(true);when(redis.execute(any(RedisCallback.class))).thenThrow(new IllegalStateException("offline"));
  assertEquals(503,new HealthController(ds,redis).health().getStatusCode().value());verify(c).close();
 }
}
