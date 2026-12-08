package com.sjdddd.sojbackend.distributed.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedNodePerformanceDaily;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 节点性能日统计服务接口
 */
public interface DistributedNodePerformanceDailyService extends IService<DistributedNodePerformanceDaily> {

    /**
     * 保存或更新节点日统计数据
     *
     * @param nodeId            节点ID
     * @param statDate          统计日期
     * @param totalTasks        总任务数
     * @param successTasks      成功任务数
     * @param failedTasks       失败任务数
     * @param avgResponseTime   平均响应时间
     * @param maxResponseTime   最大响应时间
     * @param minResponseTime   最小响应时间
     * @param avgCpuUsage       平均CPU使用率
     * @param avgMemoryUsage    平均内存使用率
     * @param avgDiskUsage      平均磁盘使用率
     * @return 是否成功
     */
    boolean saveOrUpdateDailyStats(String nodeId, Date statDate,
                                   Integer totalTasks, Integer successTasks, Integer failedTasks,
                                   Integer avgResponseTime, Integer maxResponseTime, Integer minResponseTime,
                                   BigDecimal avgCpuUsage, BigDecimal avgMemoryUsage, BigDecimal avgDiskUsage);

    /**
     * 获取节点指定日期范围的统计数据
     *
     * @param nodeId    节点ID
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @return 统计数据列表
     */
    List<DistributedNodePerformanceDaily> getStatsByDateRange(String nodeId, Date startDate, Date endDate);

    /**
     * 获取所有节点指定日期的统计数据
     *
     * @param statDate 统计日期
     * @return 统计数据列表
     */
    List<DistributedNodePerformanceDaily> getStatsByDate(Date statDate);

    /**
     * 获取节点性能趋势
     *
     * @param nodeId 节点ID
     * @param days   最近天数
     * @return 趋势数据
     */
    List<Map<String, Object>> getPerformanceTrend(String nodeId, int days);

    /**
     * 获取集群整体统计
     *
     * @param statDate 统计日期
     * @return 集群统计数据
     */
    Map<String, Object> getClusterStats(Date statDate);

    /**
     * 清理过期统计数据
     *
     * @param retentionDays 保留天数
     * @return 清理的记录数
     */
    int cleanupExpiredStats(int retentionDays);
}