package com.sjdddd.sojbackend.distributed.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedNodePerformanceDaily;
import com.sjdddd.sojbackend.distributed.service.DistributedNodePerformanceDailyService;
import com.sjdddd.sojbackend.mapper.DistributedNodePerformanceDailyMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;

/**
 * 节点性能日统计服务实现
 */
@Service
@Slf4j
public class DistributedNodePerformanceDailyServiceImpl extends ServiceImpl<DistributedNodePerformanceDailyMapper, DistributedNodePerformanceDaily>
        implements DistributedNodePerformanceDailyService {

    private static java.sql.Date day(Date value) {
        java.time.LocalDate date = value instanceof java.sql.Date sql ? sql.toLocalDate() : value.toInstant().atZone(java.time.ZoneId.of("Asia/Shanghai")).toLocalDate();
        return java.sql.Date.valueOf(date);
    }

    @Override
    public boolean saveOrUpdateDailyStats(String nodeId, Date statDate,
                                          Integer totalTasks, Integer successTasks, Integer failedTasks,
                                          Integer avgResponseTime, Integer maxResponseTime, Integer minResponseTime,
                                          BigDecimal avgCpuUsage, BigDecimal avgMemoryUsage, BigDecimal avgDiskUsage) {
        if (StringUtils.isBlank(nodeId) || statDate == null) {
            return false;
        }

        try {
            // 检查是否已存在记录
            QueryWrapper<DistributedNodePerformanceDaily> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("nodeId", nodeId)
                    .eq("statDate", day(statDate));

            DistributedNodePerformanceDaily existing = this.getOne(queryWrapper);

            DistributedNodePerformanceDaily stats;
            if (existing != null) {
                // 更新现有记录
                stats = existing;
            } else {
                // 创建新记录
                stats = new DistributedNodePerformanceDaily();
                stats.setNodeId(nodeId);
                stats.setStatDate(day(statDate));
            }

            // 设置统计数据
            stats.setTotalTasks(totalTasks != null ? totalTasks : 0);
            stats.setSuccessTasks(successTasks != null ? successTasks : 0);
            stats.setFailedTasks(failedTasks != null ? failedTasks : 0);
            stats.setAvgResponseTime(avgResponseTime != null ? avgResponseTime : 0);
            stats.setMaxResponseTime(maxResponseTime != null ? maxResponseTime : 0);
            stats.setMinResponseTime(minResponseTime != null ? minResponseTime : 0);
            stats.setAvgCpuUsage(avgCpuUsage != null ? avgCpuUsage : BigDecimal.ZERO);
            stats.setAvgMemoryUsage(avgMemoryUsage != null ? avgMemoryUsage : BigDecimal.ZERO);
            stats.setAvgDiskUsage(avgDiskUsage != null ? avgDiskUsage : BigDecimal.ZERO);

            boolean result = this.saveOrUpdate(stats);

            if (result) {
                log.debug("保存节点日统计数据成功: nodeId={}, statDate={}, totalTasks={}, successTasks={}",
                        nodeId, statDate, totalTasks, successTasks);
            }

            return result;

        } catch (Exception e) {
            log.error("保存节点日统计数据失败: nodeId={}, statDate={}", nodeId, statDate, e);
            return false;
        }
    }

    @Override
    public List<DistributedNodePerformanceDaily> getStatsByDateRange(String nodeId, Date startDate, Date endDate) {
        if (StringUtils.isBlank(nodeId) || startDate == null || endDate == null) {
            return new ArrayList<>();
        }

        try {
            return this.baseMapper.selectByDateRange(nodeId, day(startDate), day(endDate));
        } catch (Exception e) {
            log.error("获取节点日期范围统计数据失败: nodeId={}, startDate={}, endDate={}", nodeId, startDate, endDate, e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<DistributedNodePerformanceDaily> getStatsByDate(Date statDate) {
        if (statDate == null) {
            return new ArrayList<>();
        }

        try {
            return this.baseMapper.selectByStatDate(day(statDate));
        } catch (Exception e) {
            log.error("获取指定日期统计数据失败: statDate={}", statDate, e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<Map<String, Object>> getPerformanceTrend(String nodeId, int days) {
        if (StringUtils.isBlank(nodeId) || days <= 0) {
            return new ArrayList<>();
        }

        try {
            return this.baseMapper.selectPerformanceTrend(nodeId, days);
        } catch (Exception e) {
            log.error("获取节点性能趋势失败: nodeId={}, days={}", nodeId, days, e);
            return new ArrayList<>();
        }
    }

    @Override
    public Map<String, Object> getClusterStats(Date statDate) {
        if (statDate == null) {
            return new HashMap<>();
        }

        try {
            Map<String, Object> stats = this.baseMapper.selectClusterStats(day(statDate));
            return stats != null ? stats : new HashMap<>();
        } catch (Exception e) {
            log.error("获取集群统计数据失败: statDate={}", statDate, e);
            return new HashMap<>();
        }
    }

    @Override
    public int cleanupExpiredStats(int retentionDays) {
        if (retentionDays <= 0) {
            retentionDays = 30; // 默认保留30天
        }

        try {
            Calendar calendar = Calendar.getInstance();
            calendar.add(Calendar.DAY_OF_MONTH, -retentionDays);
            Date beforeDate = calendar.getTime();

            int deletedCount = this.baseMapper.deleteBeforeDate(beforeDate);
            log.info("清理过期日统计数据完成，清理了 {} 条记录（保留 {} 天）", deletedCount, retentionDays);

            return deletedCount;

        } catch (Exception e) {
            log.error("清理过期日统计数据失败", e);
            return 0;
        }
    }
}