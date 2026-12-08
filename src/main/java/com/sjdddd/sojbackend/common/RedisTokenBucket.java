package com.sjdddd.sojbackend.common;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class RedisTokenBucket {

    @Autowired
    private StringRedisTemplate redisTemplate;

    public boolean tryAcquire(String email) {
        return Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(
                "auth:mail:cooldown:" + email, "1", 60, TimeUnit.SECONDS));
    }
}
