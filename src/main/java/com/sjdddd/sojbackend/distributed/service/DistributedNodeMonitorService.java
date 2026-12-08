package com.sjdddd.sojbackend.distributed.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedNodeMonitor;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 节点监控数据服务接口
 */
public interface DistributedNodeMonitorService extends IService<DistributedNodeMonitor> {

    /**
     * 保存监控数据
     *
     * @param nodeId          节点ID
     * @param cpuUsage        CPU使用率
     * @param memoryUsage     内存使用率
     * @param diskUsage       磁盘使用率
     * @param activeTasks     活跃任务数
     * @param totalTasks      总任务数
     * @param successTasks    成功任务数
     * @param failedTasks     失败任务数
     * @param avgResponseTime 平均响应时间
     * @return 是否成功
     */
    boolean saveMonitorData(String nodeId, Double cpuUsage, Double memoryUsage, Double diskUsage,
                           Integer activeTasks, Integer totalTasks, Integer successTasks, 
                           Integer failedTasks, Integer avgResponseTime);

    /**
     * 获取节点最近的监控数据
     *
     * @param nodeId 节点ID
     * @param limit  数量限制
     * @return 监控数据列表
     */
    List<DistributedNodeMonitor> getRecentMonitorData(String nodeId, int limit);

    /**
     * 获取指定时间范围内的监控数据
     *
     * @param nodeId    节点ID
     * @param startTime 开始时间
     * @param endTime   结束时间
     * @return 监控数据列表
     */
    List<DistributedNodeMonitor> getMonitorDataByTimeRange(String nodeId, Date startTime, Date endTime);

    /**
     * 获取所有节点的实时监控统计
     *
     * @return 统计数据
     */
    List<Map<String, Object>> getRecentMonitorStats();

    /**
     * 从Redis收集并持久化监控数据
     */
    void collectAndPersistMonitorData();

    /**
     * 清理过期的监控数据
     *
     * @param retentionDays 保留天数
     * @return 清理的记录数
     */
    int cleanupExpiredData(int retentionDays);

    /**
     * 获取节点的实时监控数据（从Redis）
     *
     * @param nodeId 节点ID
     * @return 监控数据
     */
    Map<String, Object> getRealtimeMonitorData(String nodeId);

    /**
     * 获取所有节点的实时监控数据
     *
     * @return 所有节点的监控数据
     */
    Map<String, Map<String, Object>> getAllRealtimeMonitorData();
}