package com.sjdddd.sojbackend.monitor;

import tools.jackson.databind.ObjectMapper;
import com.sjdddd.sojbackend.manager.PermissionCacheManager;
import com.sjdddd.sojbackend.utils.RedisKeyScanner;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 权限系统性能监控类
 * 负责监控权限系统的性能指标、缓存状态和系统健康度
 * 
 * @author sjdddd
 */
@Component
@Slf4j
public class PermissionPerformanceMonitor {

    @Resource
    private PermissionCacheManager permissionCacheManager;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private RedisKeyScanner redisKeyScanner;

    @Resource
    private ObjectMapper objectMapper;

    private static final String MONITOR_KEY_PREFIX = "soj:permission:monitor:";
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 每5分钟收集一次性能指标
     */
    @Scheduled(fixedRate = 5 * 60 * 1000) // 5分钟
    public void collectPerformanceMetrics() {
        try {
            log.debug("开始收集权限系统性能指标...");
            
            Map<String, Object> metrics = new HashMap<>();
            metrics.put("timestamp", LocalDateTime.now().format(TIME_FORMATTER));
            
            // 收集缓存性能指标
            collectCacheMetrics(metrics);
            
            // 收集Redis连接性能指标
            collectRedisMetrics(metrics);
            
            // 收集系统资源指标
            collectSystemMetrics(metrics);
            
            // 存储性能指标
            storePerformanceMetrics(metrics);
            
            // 检查性能阈值并告警
            checkPerformanceThresholds(metrics);
            
            log.debug("权限系统性能指标收集完成");
            
        } catch (Exception e) {
            log.error("收集权限系统性能指标失败", e);
        }
    }

    /**
     * 收集缓存性能指标
     */
    private void collectCacheMetrics(Map<String, Object> metrics) {
        try {
            // 获取缓存统计信息
            Map<String, Object> cacheStats = permissionCacheManager.getCacheStats();
            metrics.put("cacheStats", cacheStats);
            
            // 计算缓存大小
            long userCacheSize = getCacheSize("permission:user:*");
            long roleCacheSize = getCacheSize("permission:role:*");
            long resourceCacheSize = getCacheSize("permission:resource:*");
            
            Map<String, Object> cacheSizes = new HashMap<>();
            cacheSizes.put("userCacheSize", userCacheSize);
            cacheSizes.put("roleCacheSize", roleCacheSize);
            cacheSizes.put("resourceCacheSize", resourceCacheSize);
            cacheSizes.put("totalCacheSize", userCacheSize + roleCacheSize + resourceCacheSize);
            
            metrics.put("cacheSizes", cacheSizes);
            
            // 计算平均缓存命中率
            double avgHitRate = calculateAverageHitRate(cacheStats);
            metrics.put("averageHitRate", avgHitRate);
            
        } catch (Exception e) {
            log.warn("收集缓存性能指标失败", e);
        }
    }

    /**
     * 收集Redis连接性能指标
     */
    private void collectRedisMetrics(Map<String, Object> metrics) {
        try {
            long startTime = System.currentTimeMillis();
            
            // 测试Redis连接延迟
            redisTemplate.opsForValue().set("permission:health:check", "ok", 1, TimeUnit.SECONDS);
            String result = (String) redisTemplate.opsForValue().get("permission:health:check");
            
            long responseTime = System.currentTimeMillis() - startTime;
            
            Map<String, Object> redisMetrics = new HashMap<>();
            redisMetrics.put("connectionHealthy", "ok".equals(result));
            redisMetrics.put("responseTimeMs", responseTime);
            redisMetrics.put("connectionStatus", "ok".equals(result) ? "healthy" : "unhealthy");
            
            metrics.put("redisMetrics", redisMetrics);
            
        } catch (Exception e) {
            log.warn("收集Redis性能指标失败", e);
            Map<String, Object> redisMetrics = new HashMap<>();
            redisMetrics.put("connectionHealthy", false);
            redisMetrics.put("responseTimeMs", -1);
            redisMetrics.put("connectionStatus", "error");
            redisMetrics.put("error", e.getMessage());
            metrics.put("redisMetrics", redisMetrics);
        }
    }

    /**
     * 收集系统资源指标
     */
    private void collectSystemMetrics(Map<String, Object> metrics) {
        try {
            Runtime runtime = Runtime.getRuntime();
            
            Map<String, Object> systemMetrics = new HashMap<>();
            systemMetrics.put("totalMemoryMB", runtime.totalMemory() / 1024 / 1024);
            systemMetrics.put("freeMemoryMB", runtime.freeMemory() / 1024 / 1024);
            systemMetrics.put("usedMemoryMB", (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024);
            systemMetrics.put("maxMemoryMB", runtime.maxMemory() / 1024 / 1024);
            systemMetrics.put("availableProcessors", runtime.availableProcessors());
            
            // 计算内存使用率
            double memoryUsagePercent = (double) (runtime.totalMemory() - runtime.freeMemory()) / runtime.maxMemory() * 100;
            systemMetrics.put("memoryUsagePercent", Math.round(memoryUsagePercent * 100.0) / 100.0);
            
            metrics.put("systemMetrics", systemMetrics);
            
        } catch (Exception e) {
            log.warn("收集系统资源指标失败", e);
        }
    }

    /**
     * 存储性能指标
     */
    private void storePerformanceMetrics(Map<String, Object> metrics) {
        try {
            String key = MONITOR_KEY_PREFIX + "metrics:" + System.currentTimeMillis();
            // 将HashMap转换为JSON字符串存储，避免序列化问题
            String jsonValue = objectMapper.writeValueAsString(metrics);
            redisTemplate.opsForValue().set(key, jsonValue, 24, TimeUnit.HOURS); // 保存24小时
            
            // 清理过期的指标数据（保留最近7天）
            cleanupOldMetrics();
            
        } catch (Exception e) {
            log.warn("存储性能指标失败", e);
        }
    }

    /**
     * 检查性能阈值并告警
     */
    private void checkPerformanceThresholds(Map<String, Object> metrics) {
        try {
            // 检查缓存命中率
            Double avgHitRate = (Double) metrics.get("averageHitRate");
            if (avgHitRate != null && avgHitRate < 80.0) {
                log.warn("权限系统缓存命中率较低: {}%, 建议检查缓存策略和预热机制", avgHitRate);
            }
            
            // 检查Redis响应时间
            @SuppressWarnings("unchecked")
            Map<String, Object> redisMetrics = (Map<String, Object>) metrics.get("redisMetrics");
            if (redisMetrics != null) {
                Long responseTime = (Long) redisMetrics.get("responseTimeMs");
                if (responseTime != null && responseTime > 100) {
                    log.warn("Redis响应时间较慢: {}ms, 建议检查Redis连接和网络状况", responseTime);
                }
                
                Boolean connectionHealthy = (Boolean) redisMetrics.get("connectionHealthy");
                if (connectionHealthy != null && !connectionHealthy) {
                    log.error("Redis连接异常，权限缓存可能无法正常工作");
                }
            }
            
            // 检查内存使用率
            @SuppressWarnings("unchecked")
            Map<String, Object> systemMetrics = (Map<String, Object>) metrics.get("systemMetrics");
            if (systemMetrics != null) {
                Double memoryUsage = (Double) systemMetrics.get("memoryUsagePercent");
                if (memoryUsage != null && memoryUsage > 85.0) {
                    log.warn("系统内存使用率较高: {}%, 建议检查内存泄漏和优化缓存大小", memoryUsage);
                }
            }
            
            // 检查缓存大小
            @SuppressWarnings("unchecked")
            Map<String, Object> cacheSizes = (Map<String, Object>) metrics.get("cacheSizes");
            if (cacheSizes != null) {
                Long totalCacheSize = (Long) cacheSizes.get("totalCacheSize");
                if (totalCacheSize != null && totalCacheSize > 100000) {
                    log.warn("权限缓存条目数过多: {}, 建议检查缓存清理策略", totalCacheSize);
                }
            }
            
        } catch (Exception e) {
            log.warn("检查性能阈值失败", e);
        }
    }

    /**
     * 获取缓存大小
     */
    private long getCacheSize(String pattern) {
        try {
            Set<String> keys = redisKeyScanner.scanKeys(pattern);
            return keys != null ? keys.size() : 0;
        } catch (Exception e) {
            log.debug("获取缓存大小失败, pattern: {}", pattern, e);
            return 0;
        }
    }

    /**
     * 计算平均缓存命中率
     */
    private double calculateAverageHitRate(Map<String, Object> cacheStats) {
        try {
            double totalHitRate = 0.0;
            int cacheTypeCount = 0;
            
            String[] cacheTypes = {"userCache", "roleCache", "resourceCache"};
            
            for (String cacheType : cacheTypes) {
                @SuppressWarnings("unchecked")
                Map<String, Object> typeStats = (Map<String, Object>) cacheStats.get(cacheType);
                if (typeStats != null) {
                    String hitRateStr = (String) typeStats.get("hitRate");
                    if (hitRateStr != null && hitRateStr.endsWith("%")) {
                        double hitRate = Double.parseDouble(hitRateStr.substring(0, hitRateStr.length() - 1));
                        totalHitRate += hitRate;
                        cacheTypeCount++;
                    }
                }
            }
            
            return cacheTypeCount > 0 ? totalHitRate / cacheTypeCount : 0.0;
            
        } catch (Exception e) {
            log.debug("计算平均缓存命中率失败", e);
            return 0.0;
        }
    }

    /**
     * 清理过期的指标数据
     */
    private void cleanupOldMetrics() {
        try {
            String pattern = MONITOR_KEY_PREFIX + "metrics:*";
            Set<String> keys = redisKeyScanner.scanKeys(pattern);
            
            if (keys != null && keys.size() > 1000) { // 如果指标数据太多，清理最老的
                long currentTime = System.currentTimeMillis();
                long sevenDaysAgo = currentTime - (7 * 24 * 60 * 60 * 1000); // 7天前
                
                int deletedCount = 0;
                for (String key : keys) {
                    try {
                        String timestampStr = key.substring(key.lastIndexOf(':') + 1);
                        long timestamp = Long.parseLong(timestampStr);
                        
                        if (timestamp < sevenDaysAgo) {
                            redisTemplate.delete(key);
                            deletedCount++;
                        }
                    } catch (Exception e) {
                        // 忽略解析错误的key
                    }
                }
                
                if (deletedCount > 0) {
                    log.info("清理过期的性能指标数据，删除数量: {}", deletedCount);
                }
            }
            
        } catch (Exception e) {
            log.warn("清理过期指标数据失败", e);
        }
    }

    /**
     * 获取最近的性能报告
     */
    public Map<String, Object> getRecentPerformanceReport() {
        try {
            String pattern = MONITOR_KEY_PREFIX + "metrics:*";
            Set<String> keys = redisKeyScanner.scanKeys(pattern);
            
            if (keys == null || keys.isEmpty()) {
                return createEmptyReport();
            }
            
            // 获取最新的指标数据
            String latestKey = keys.stream()
                .max((k1, k2) -> {
                    try {
                        long t1 = Long.parseLong(k1.substring(k1.lastIndexOf(':') + 1));
                        long t2 = Long.parseLong(k2.substring(k2.lastIndexOf(':') + 1));
                        return Long.compare(t1, t2);
                    } catch (Exception e) {
                        return 0;
                    }
                })
                .orElse(null);
            
            if (latestKey != null) {
                @SuppressWarnings("unchecked")
                Map<String, Object> latestMetrics = (Map<String, Object>) redisTemplate.opsForValue().get(latestKey);
                
                if (latestMetrics != null) {
                    // 添加一些汇总信息
                    latestMetrics.put("totalMetricsCount", keys.size());
                    latestMetrics.put("reportGeneratedAt", LocalDateTime.now().format(TIME_FORMATTER));
                    return latestMetrics;
                }
            }
            
            return createEmptyReport();
            
        } catch (Exception e) {
            log.error("获取性能报告失败", e);
            return createEmptyReport();
        }
    }

    /**
     * 创建空的性能报告
     */
    private Map<String, Object> createEmptyReport() {
        Map<String, Object> report = new HashMap<>();
        report.put("status", "no_data");
        report.put("message", "暂无性能监控数据");
        report.put("reportGeneratedAt", LocalDateTime.now().format(TIME_FORMATTER));
        return report;
    }

    /**
     * 每天凌晨生成性能日报
     */
    @Scheduled(cron = "0 0 1 * * ?") // 每天凌晨1点
    public void generateDailyPerformanceReport() {
        try {
            log.info("开始生成权限系统性能日报...");
            
            Map<String, Object> dailyReport = new HashMap<>();
            dailyReport.put("reportType", "daily");
            dailyReport.put("reportDate", LocalDateTime.now().minusDays(1).toLocalDate().toString());
            
            // 获取昨天的所有指标数据
            String pattern = MONITOR_KEY_PREFIX + "metrics:*";
            Set<String> keys = redisKeyScanner.scanKeys(pattern);
            
            if (keys != null && !keys.isEmpty()) {
                // 统计昨天的性能数据
                calculateDailyStats(dailyReport, keys);
            }
            
            // 存储日报
            String reportKey = MONITOR_KEY_PREFIX + "daily_report:" + LocalDateTime.now().minusDays(1).toLocalDate();
            redisTemplate.opsForValue().set(reportKey, dailyReport, 30, TimeUnit.DAYS);
            
            log.info("权限系统性能日报生成完成");
            
        } catch (Exception e) {
            log.error("生成性能日报失败", e);
        }
    }

    /**
     * 计算每日统计数据
     */
    private void calculateDailyStats(Map<String, Object> dailyReport, Set<String> keys) {
        try {
            long yesterday = System.currentTimeMillis() - (24 * 60 * 60 * 1000);
            long todayStart = System.currentTimeMillis() - (System.currentTimeMillis() % (24 * 60 * 60 * 1000));
            
            double totalHitRate = 0.0;
            long totalResponseTime = 0L;
            double totalMemoryUsage = 0.0;
            int validMetricsCount = 0;
            
            for (String key : keys) {
                try {
                    String timestampStr = key.substring(key.lastIndexOf(':') + 1);
                    long timestamp = Long.parseLong(timestampStr);
                    
                    // 只统计昨天的数据
                    if (timestamp >= yesterday && timestamp < todayStart) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> metrics = (Map<String, Object>) redisTemplate.opsForValue().get(key);
                        
                        if (metrics != null) {
                            // 累计各项指标
                            Double avgHitRate = (Double) metrics.get("averageHitRate");
                            if (avgHitRate != null) {
                                totalHitRate += avgHitRate;
                            }
                            
                            @SuppressWarnings("unchecked")
                            Map<String, Object> redisMetrics = (Map<String, Object>) metrics.get("redisMetrics");
                            if (redisMetrics != null) {
                                Long responseTime = (Long) redisMetrics.get("responseTimeMs");
                                if (responseTime != null) {
                                    totalResponseTime += responseTime;
                                }
                            }
                            
                            @SuppressWarnings("unchecked")
                            Map<String, Object> systemMetrics = (Map<String, Object>) metrics.get("systemMetrics");
                            if (systemMetrics != null) {
                                Double memoryUsage = (Double) systemMetrics.get("memoryUsagePercent");
                                if (memoryUsage != null) {
                                    totalMemoryUsage += memoryUsage;
                                }
                            }
                            
                            validMetricsCount++;
                        }
                    }
                } catch (Exception e) {
                    // 忽略单个指标的解析错误
                }
            }
            
            // 计算平均值
            if (validMetricsCount > 0) {
                dailyReport.put("averageHitRate", Math.round(totalHitRate / validMetricsCount * 100.0) / 100.0);
                dailyReport.put("averageResponseTime", totalResponseTime / validMetricsCount);
                dailyReport.put("averageMemoryUsage", Math.round(totalMemoryUsage / validMetricsCount * 100.0) / 100.0);
                dailyReport.put("totalMetricsCount", validMetricsCount);
            }
            
        } catch (Exception e) {
            log.warn("计算每日统计数据失败", e);
        }
    }
}