package com.sjdddd.sojbackend.distributed.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedSystemAlert;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 系统告警服务接口
 */
public interface DistributedSystemAlertService extends IService<DistributedSystemAlert> {

    /**
     * 创建告警
     *
     * @param alertType  告警类型
     * @param alertLevel 告警级别
     * @param nodeId     节点ID（可选）
     * @param title      告警标题
     * @param content    告警内容
     * @return 是否成功
     */
    boolean createAlert(String alertType, Integer alertLevel, String nodeId, String title, String content);

    /**
     * 创建节点CPU告警
     *
     * @param nodeId   节点ID
     * @param cpuUsage CPU使用率
     * @return 是否成功
     */
    boolean createCpuAlert(String nodeId, double cpuUsage);

    /**
     * 创建节点内存告警
     *
     * @param nodeId      节点ID
     * @param memoryUsage 内存使用率
     * @return 是否成功
     */
    boolean createMemoryAlert(String nodeId, double memoryUsage);

    /**
     * 创建节点磁盘告警
     *
     * @param nodeId    节点ID
     * @param diskUsage 磁盘使用率
     * @return 是否成功
     */
    boolean createDiskAlert(String nodeId, double diskUsage);

    /**
     * 创建队列拥堵告警
     *
     * @param nodeId      节点ID
     * @param activeTasks 活跃任务数
     * @return 是否成功
     */
    boolean createQueueAlert(String nodeId, int activeTasks);

    /**
     * 创建节点离线告警
     *
     * @param nodeId 节点ID
     * @return 是否成功
     */
    boolean createNodeOfflineAlert(String nodeId);

    /**
     * 创建心跳超时告警
     *
     * @param nodeId 节点ID
     * @return 是否成功
     */
    boolean createHeartbeatTimeoutAlert(String nodeId);

    /**
     * 创建系统异常告警
     *
     * @param title   告警标题
     * @param content 告警内容
     * @return 是否成功
     */
    boolean createSystemErrorAlert(String title, String content);

    /**
     * 处理告警
     *
     * @param alertId    告警ID
     * @param handlerId  处理人ID
     * @param handleNote 处理备注
     * @return 是否成功
     */
    boolean handleAlert(Long alertId, Long handlerId, String handleNote);

    /**
     * 批量处理告警
     *
     * @param alertIds   告警ID列表
     * @param handlerId  处理人ID
     * @param handleNote 处理备注
     * @return 处理成功的数量
     */
    int batchHandleAlerts(List<Long> alertIds, Long handlerId, String handleNote);

    /**
     * 忽略告警（标记为已处理但不记录处理人）
     *
     * @param alertId 告警ID
     * @return 是否成功
     */
    boolean ignoreAlert(Long alertId);

    boolean ignoreAlert(Long alertId, String remark);

    /**
     * 获取未处理告警统计
     *
     * @return 统计数据
     */
    List<Map<String, Object>> getPendingAlertStats();

    /**
     * 获取指定时间范围内的告警统计
     *
     * @param startTime 开始时间
     * @param endTime   结束时间
     * @return 统计数据
     */
    List<Map<String, Object>> getAlertStatsByTimeRange(Date startTime, Date endTime);

    /**
     * 获取节点告警统计
     *
     * @param nodeId 节点ID
     * @return 统计数据
     */
    List<Map<String, Object>> getAlertStatsByNodeId(String nodeId);

    /**
     * 检查是否需要创建告警（避免重复告警）
     *
     * @param alertType 告警类型
     * @param nodeId    节点ID
     * @param minutes   时间窗口（分钟）
     * @return 是否需要创建
     */
    boolean shouldCreateAlert(String alertType, String nodeId, int minutes);

    /**
     * 批量忽略告警
     *
     * @param alertIds 告警ID列表
     * @param remark   忽略原因
     * @return 忽略成功的数量
     */
    int batchIgnoreAlerts(List<Long> alertIds, String remark);

    /**
     * 自动忽略告警
     * @param hours 时间
     * @return 忽略成功的数量
     */
    int autoResolveExpiredAlerts(int hours);
}
