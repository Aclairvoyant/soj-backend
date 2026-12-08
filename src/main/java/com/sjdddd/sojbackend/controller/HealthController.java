package com.sjdddd.sojbackend.controller;

import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import javax.sql.DataSource;

/** Readiness: the API can serve requests only when both persistence stores respond. */
@RestController
public class HealthController {
    private final DataSource dataSource;
    private final StringRedisTemplate redis;

    public HealthController(DataSource dataSource, StringRedisTemplate redis) {
        this.dataSource = dataSource;
        this.redis = redis;
    }

    @GetMapping({"/health", "/health/ready"})
    public ResponseEntity<BaseResponse<String>> health() {
        try (var connection = dataSource.getConnection()) {
            if (!connection.isValid(2) || !"PONG".equals(redis.execute((RedisCallback<String>) c -> c.ping()))) {
                return unavailable();
            }
            return ResponseEntity.ok(ResultUtils.success("ok"));
        } catch (Exception ignored) {
            return unavailable();
        }
    }

    private ResponseEntity<BaseResponse<String>> unavailable() {
        return ResponseEntity.status(503).body(new BaseResponse<>(ErrorCode.SYSTEM_ERROR.getCode(), null, "依赖服务未就绪"));
    }
}
