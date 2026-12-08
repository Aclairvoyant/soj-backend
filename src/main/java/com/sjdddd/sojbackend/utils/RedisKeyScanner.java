package com.sjdddd.sojbackend.utils;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 基于 Redis SCAN 的非阻塞键扫描工具
 * 替代阻塞整个 Redis 实例的 KEYS 命令
 */
@Component
@Slf4j
public class RedisKeyScanner {

    public static final long DEFAULT_SCAN_COUNT = 200L;

    private final RedisTemplate<String, Object> redisTemplate;

    public RedisKeyScanner(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 使用 SCAN 按模式扫描匹配的键
     */
    public Set<String> scanKeys(String pattern) {
        return scanKeys(pattern, DEFAULT_SCAN_COUNT);
    }

    /**
     * 使用 SCAN 按模式与批次大小扫描匹配的键
     */
    public Set<String> scanKeys(String pattern, long count) {
        Set<String> keys = new LinkedHashSet<>();
        if (pattern == null || pattern.isEmpty() || redisTemplate == null) {
            return keys;
        }
        long batchSize = count > 0 ? count : DEFAULT_SCAN_COUNT;
        ScanOptions options = ScanOptions.scanOptions()
                .match(pattern)
                .count(batchSize)
                .build();
        try (Cursor<String> cursor = redisTemplate.scan(options)) {
            if (cursor != null) {
                while (cursor.hasNext()) {
                    keys.add(cursor.next());
                }
            }
        }
        return keys;
    }

    /**
     * 统计匹配模式的键数量
     */
    public long countKeys(String pattern) {
        return scanKeys(pattern).size();
    }

    /**
     * 按模式扫描并删除匹配的键
     */
    public long deleteByPattern(String pattern) {
        Set<String> keys = scanKeys(pattern);
        if (keys.isEmpty()) {
            return 0L;
        }
        Long deleted = redisTemplate.delete(keys);
        return deleted != null ? deleted : 0L;
    }
}
