package com.sjdddd.sojbackend.distributed.schedule;

import com.sjdddd.sojbackend.distributed.config.DistributedJudgeProperties;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedNodeMonitor;
import com.sjdddd.sojbackend.distributed.service.*;
import com.sjdddd.sojbackend.mapper.DistributedNodeMonitorMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.function.Function;

@Component
@ConditionalOnProperty(prefix = "distributed.judge", name = "enabled", havingValue = "true")
@Slf4j
public class MonitorDataCollectTask {
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    @Resource private DistributedNodeMonitorService distributedNodeMonitorService;
    @Resource private DistributedJudgeProperties distributedJudgeConfig;
    @Resource private DistributedSystemAlertService distributedSystemAlertService;
    @Resource private DistributedNodePerformanceDailyService distributedNodePerformanceDailyService;
    @Resource private ConfigDrivenStrategyManager configStrategyManager;
    @Resource private DistributedNodeMonitorMapper monitorMapper;
    @Resource private RedissonClient redissonClient;

    @Scheduled(fixedDelay = 60000)
    public void collectMonitorData() {
        if (!configStrategyManager.isMonitoringEnabled()) return;
        try { distributedNodeMonitorService.collectAndPersistMonitorData(); }
        catch (Exception e) { log.error("收集监控数据失败", e); }
    }

    @Scheduled(cron = "0 0 2 * * ?", zone = "Asia/Shanghai")
    public void cleanupExpiredMonitorData() {
        try {
            distributedNodeMonitorService.cleanupExpiredData(configStrategyManager.getMonitorDataRetentionDays());
            distributedNodePerformanceDailyService.cleanupExpiredStats(90);
        } catch (Exception e) { log.error("清理监控历史失败", e); }
    }

    public static Date[] dayWindow(LocalDate day) {
        return new Date[]{Date.from(day.atStartOfDay(ZONE).toInstant()), Date.from(day.plusDays(1).atStartOfDay(ZONE).toInstant())};
    }

    @Scheduled(cron = "0 0 1 * * ?", zone = "Asia/Shanghai")
    public void generatePerformanceStats() {
        if (!configStrategyManager.isMonitoringEnabled()) return;
        var lock = redissonClient.getLock("distributed:monitor:daily-aggregation");
        if (!lock.tryLock()) return;
        try {
            LocalDate day = LocalDate.now(ZONE).minusDays(1);
            Date[] window = dayWindow(day);
            for (String id : monitorMapper.selectNodeIdsInRange(window[0], window[1])) {
                // Include the last sample before midnight as the baseline, even for nodes now offline.
                List<DistributedNodeMonitor> samples = monitorMapper.selectByTimeRange(id, window[0], new Date(window[1].getTime() - 1));
                if (samples.isEmpty()) continue;
                DistributedNodeMonitor baseline = monitorMapper.selectBaseline(id, window[0]);
                distributedNodePerformanceDailyService.saveOrUpdateDailyStats(id, java.sql.Date.valueOf(day),
                        counterDelta(samples, baseline, DistributedNodeMonitor::getTotalTasks),
                        counterDelta(samples, baseline, DistributedNodeMonitor::getSuccessTasks),
                        counterDelta(samples, baseline, DistributedNodeMonitor::getFailedTasks),
                        (int) samples.stream().map(DistributedNodeMonitor::getAvgResponseTime).filter(Objects::nonNull).mapToInt(Integer::intValue).average().orElse(0),
                        samples.stream().map(DistributedNodeMonitor::getAvgResponseTime).filter(Objects::nonNull).mapToInt(Integer::intValue).max().orElse(0),
                        samples.stream().map(DistributedNodeMonitor::getAvgResponseTime).filter(Objects::nonNull).mapToInt(Integer::intValue).min().orElse(0),
                        average(samples, DistributedNodeMonitor::getCpuUsage), average(samples, DistributedNodeMonitor::getMemoryUsage), average(samples, DistributedNodeMonitor::getDiskUsage));
            }
        } catch (Exception e) { log.error("生成日统计失败", e); }
        finally { lock.unlock(); }
    }

    // Counters restart from zero when a sandbox restarts. Missing baselines start with the first observed sample.
    public static int counterDelta(List<DistributedNodeMonitor> samples, DistributedNodeMonitor baseline, Function<DistributedNodeMonitor, Integer> counter) {
        Integer previous = baseline == null ? null : counter.apply(baseline);
        long total = 0;
        for (var sample : samples) {
            Integer current = counter.apply(sample);
            if (current == null) continue;
            if (previous != null) total += current >= previous ? current - previous : Math.max(0, current);
            previous = current;
        }
        return Math.toIntExact(total);
    }
    private BigDecimal average(List<DistributedNodeMonitor> data, Function<DistributedNodeMonitor, BigDecimal> metric) {
        return BigDecimal.valueOf(data.stream().map(metric).filter(Objects::nonNull).mapToDouble(BigDecimal::doubleValue).average().orElse(0));
    }

    @Scheduled(cron = "0 0 3 * * ?", zone = "Asia/Shanghai")
    public void autoResolveExpiredAlerts() {
        if (configStrategyManager.isAlertEnabled()) distributedSystemAlertService.autoResolveExpiredAlerts(24);
    }

    @Scheduled(fixedDelay = 30000)
    public void checkNodeHealthStatus() {
        if (!configStrategyManager.isMonitoringEnabled() || !configStrategyManager.isAlertEnabled()) return;
        try {
            for (var entry : distributedNodeMonitorService.getAllRealtimeMonitorData().entrySet()) {
                checkRule(entry.getKey(), entry.getValue(), "high_cpu_usage", "cpuUsage", "CPU_HIGH", distributedJudgeConfig.getAlert().getCpuThreshold());
                checkRule(entry.getKey(), entry.getValue(), "high_memory_usage", "memoryUsage", "MEMORY_HIGH", distributedJudgeConfig.getAlert().getMemoryThreshold());
                checkRule(entry.getKey(), entry.getValue(), "high_disk_usage", "diskUsage", "DISK_HIGH", 85);
                checkRule(entry.getKey(), entry.getValue(), "queue_overflow", "activeTasks", "QUEUE_FULL", distributedJudgeConfig.getAlert().getQueueThreshold());
            }
        } catch (Exception e) { log.error("检查监控告警失败", e); }
    }
    private final Map<String, Long> breachSince = new java.util.concurrent.ConcurrentHashMap<>();
    private void checkRule(String id, Map<String, Object> metrics, String name, String metric, String type, double fallback) {
        var rule = configStrategyManager.getAlertRuleConfig(name);
        if (!rule.isEnabled() || metrics.get(metric) == null) return;
        double threshold = fallback;
        var matcher = java.util.regex.Pattern.compile(">=?\\s*([0-9.]+)").matcher(rule.getCondition());
        if (matcher.find()) threshold = Double.parseDouble(matcher.group(1));
        double value = Double.parseDouble(metrics.get(metric).toString());
        String key=id+":"+type;
        if(value<=threshold) {breachSince.remove(key);return;}
        long since=breachSince.computeIfAbsent(key,ignored->System.currentTimeMillis());
        if(System.currentTimeMillis()-since >= rule.getDuration()*1000L)
            distributedSystemAlertService.createAlert(type, rule.getLevel(), id, "节点 " + id + " " + type, metric + "=" + value + "，阈值=" + threshold);
    }
}
