package com.sjdddd.sojbackend.service.impl;

import com.sjdddd.sojbackend.common.RedisTokenBucket;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.utils.MailUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="REDIS_TEST_PORT", matches="[0-9]+")
class MailProtocolIntegrationTest {
    @Test void scopedCodeHasOneWinnerAndDeniedRetryDoesNotExtendWait() throws Exception {
        var factory = new LettuceConnectionFactory("127.0.0.1", Integer.parseInt(System.getenv("REDIS_TEST_PORT")));
        factory.afterPropertiesSet(); factory.start();
        var redis = new StringRedisTemplate(factory);
        var mail = new MailUtils();
        var limiter = new RedisTokenBucket();
        ReflectionTestUtils.setField(mail, "redisTemplate", redis);
        ReflectionTestUtils.setField(limiter, "redisTemplate", redis);
        String email = UUID.randomUUID() + "@example.invalid";
        String cooldown = "auth:mail:cooldown:" + email;
        String login = "auth:mail:code:login:" + email;
        String reset = "auth:mail:code:reset:" + email;
        try (var pool = Executors.newFixedThreadPool(2)) {
            redis.opsForValue().set(login, "123456", Duration.ofMinutes(5));
            redis.opsForValue().set(reset, "654321", Duration.ofMinutes(5));
            assertThrows(BusinessException.class, () -> mail.consume(email, "reset", "123456"));
            var start = new CountDownLatch(1);
            Callable<Boolean> use = () -> {
                start.await();
                try { mail.consume(email, "login", "123456"); return true; }
                catch (BusinessException e) { return false; }
            };
            var first = pool.submit(use); var second = pool.submit(use); start.countDown();
            assertNotEquals(first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS));
            mail.consume(email, "reset", "654321");
            assertTrue(limiter.tryAcquire(email));
            redis.expire(cooldown, Duration.ofSeconds(2));
            assertFalse(limiter.tryAcquire(email));
            assertTrue(redis.getExpire(cooldown, TimeUnit.MILLISECONDS) <= 2000);
        } finally { redis.delete(List.of(cooldown, login, reset)); factory.destroy(); }
    }
}
