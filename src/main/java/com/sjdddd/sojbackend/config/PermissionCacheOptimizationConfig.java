package com.sjdddd.sojbackend.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.KeyGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * 权限系统性能优化配置类
 * 配置分级缓存、连接池优化、缓存策略等
 * 
 * @author sjdddd
 */
@Configuration
@EnableCaching
@Slf4j
public class PermissionCacheOptimizationConfig {

    /**
     * 配置Redis缓存管理器，针对权限系统进行优化
     */
    @Bean("permissionRedisCacheManager")
    @Primary
    public CacheManager permissionRedisCacheManager(RedisConnectionFactory redisConnectionFactory) {
        // 基础缓存配置
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(30)) // 默认缓存30分钟
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(new GenericJackson2JsonRedisSerializer()))
                .disableCachingNullValues() // 不缓存null值
                .computePrefixWith(cacheName -> "soj:permission:" + cacheName + ":");

        // 不同类型的缓存使用不同的过期时间
        Map<String, RedisCacheConfiguration> cacheConfigurations = new HashMap<>();
        
        // 用户权限缓存 - 30分钟
        cacheConfigurations.put("userPermissions", defaultConfig.entryTtl(Duration.ofMinutes(30)));
        
        // 角色权限缓存 - 60分钟（更稳定）
        cacheConfigurations.put("rolePermissions", defaultConfig.entryTtl(Duration.ofMinutes(60)));
        
        // 资源权限缓存 - 15分钟（更动态）
        cacheConfigurations.put("resourcePermissions", defaultConfig.entryTtl(Duration.ofMinutes(15)));
        
        // 权限操作日志 - 5分钟（查询频率较低）
        cacheConfigurations.put("operationLogs", defaultConfig.entryTtl(Duration.ofMinutes(5)));
        
        // 系统配置缓存 - 120分钟（相对稳定）
        cacheConfigurations.put("systemConfig", defaultConfig.entryTtl(Duration.ofMinutes(120)));

        return RedisCacheManager.builder(redisConnectionFactory)
                .cacheDefaults(defaultConfig)
                .withInitialCacheConfigurations(cacheConfigurations)
                .build();
    }

    /**
     * 自定义缓存键生成器，优化缓存键的生成策略
     */
    @Bean
    public KeyGenerator permissionKeyGenerator() {
        return new KeyGenerator() {
            @Override
            public Object generate(Object target, Method method, Object... params) {
                StringBuilder keyBuilder = new StringBuilder();
                
                // 添加类名
                keyBuilder.append(target.getClass().getSimpleName()).append(":");
                
                // 添加方法名
                keyBuilder.append(method.getName()).append(":");
                
                // 添加参数
                for (Object param : params) {
                    if (param != null) {
                        keyBuilder.append(param.toString()).append(":");
                    } else {
                        keyBuilder.append("null:");
                    }
                }
                
                // 移除最后一个冒号
                if (keyBuilder.length() > 0) {
                    keyBuilder.deleteCharAt(keyBuilder.length() - 1);
                }
                
                String key = keyBuilder.toString();
                
                // 如果key太长，使用hash
                if (key.length() > 250) {
                    key = target.getClass().getSimpleName() + ":" + method.getName() + ":" + key.hashCode();
                }
                
                return key;
            }
        };
    }

    /**
     * 权限缓存预热配置
     */
    @Bean
    public PermissionCacheWarmupConfig permissionCacheWarmupConfig() {
        return new PermissionCacheWarmupConfig();
    }

    /**
     * 权限缓存统计配置
     */
    @Bean
    public PermissionCacheStatsConfig permissionCacheStatsConfig() {
        return new PermissionCacheStatsConfig();
    }

    /**
     * 权限缓存预热配置类
     */
    public static class PermissionCacheWarmupConfig {
        
        /**
         * 缓存预热策略配置
         */
        public Map<String, Object> getWarmupConfig() {
            Map<String, Object> config = new HashMap<>();
            
            // 是否启用缓存预热
            config.put("enabled", true);
            
            // 预热的用户数量限制（活跃用户）
            config.put("maxUsersToWarmup", 1000);
            
            // 预热的角色数量限制
            config.put("maxRolesToWarmup", 50);
            
            // 预热的资源权限数量限制
            config.put("maxResourcePermissionsToWarmup", 5000);
            
            // 预热执行间隔（分钟）
            config.put("warmupIntervalMinutes", 60);
            
            // 预热时是否并行执行
            config.put("parallelWarmup", true);
            
            // 并行执行的线程池大小
            config.put("warmupThreadPoolSize", 5);
            
            return config;
        }
    }

    /**
     * 权限缓存统计配置类
     */
    public static class PermissionCacheStatsConfig {
        
        /**
         * 缓存统计配置
         */
        public Map<String, Object> getStatsConfig() {
            Map<String, Object> config = new HashMap<>();
            
            // 是否启用缓存统计
            config.put("enabled", true);
            
            // 统计数据保留时间（天）
            config.put("statsRetentionDays", 7);
            
            // 统计数据采样间隔（秒）
            config.put("statsSampleIntervalSeconds", 60);
            
            // 缓存命中率阈值（低于此值时告警）
            config.put("hitRateThreshold", 0.8);
            
            // 是否记录慢查询（缓存未命中导致的数据库查询）
            config.put("recordSlowQueries", true);
            
            // 慢查询阈值（毫秒）
            config.put("slowQueryThresholdMs", 500);
            
            return config;
        }
    }
}