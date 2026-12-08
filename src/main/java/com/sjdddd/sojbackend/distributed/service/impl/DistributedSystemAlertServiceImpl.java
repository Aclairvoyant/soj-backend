package com.sjdddd.sojbackend.distributed.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.distributed.config.DistributedJudgeProperties;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedSystemAlert;
import com.sjdddd.sojbackend.distributed.model.enums.AlertLevelEnum;
import com.sjdddd.sojbackend.distributed.model.enums.AlertStatusEnum;
import com.sjdddd.sojbackend.distributed.model.enums.AlertTypeEnum;
import com.sjdddd.sojbackend.distributed.service.DistributedSystemAlertService;
import com.sjdddd.sojbackend.mapper.DistributedSystemAlertMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 系统告警服务实现
 */
@Service
@Slf4j
public class DistributedSystemAlertServiceImpl extends ServiceImpl<DistributedSystemAlertMapper, DistributedSystemAlert>
        implements DistributedSystemAlertService {

    @Resource
    private DistributedJudgeProperties distributedJudgeConfig;

    private static final int ALERT_DEDUPLICATION_MINUTES = 30; // 告警去重时间窗口（分钟）

    @Override
    public boolean createAlert(String alertType, Integer alertLevel, String nodeId, String title, String content) {
        if (AlertTypeEnum.getEnumByValue(alertType) == null || AlertLevelEnum.getEnumByValue(alertLevel) == null || StringUtils.isBlank(title)) {
            log.warn("创建告警参数不完整: alertType={}, alertLevel={}, title={}", alertType, alertLevel, title);
            return false;
        }

        // 检查是否需要创建告警（避免重复）
        if (!shouldCreateAlert(alertType, nodeId, ALERT_DEDUPLICATION_MINUTES)) {
            log.debug("跳过重复告警: alertType={}, nodeId={}", alertType, nodeId);
            return false; // 去重跳过时如实返回未创建
        }

        try {
            DistributedSystemAlert alert = new DistributedSystemAlert();
            alert.setAlertType(alertType);
            alert.setAlertLevel(alertLevel);
            alert.setNodeId(nodeId);
            alert.setTitle(title);
            alert.setContent(content);
            alert.setStatus(AlertStatusEnum.PENDING.getValue());

            boolean result = this.save(alert);
            
            if (result) {
                log.info("创建告警成功: type={}, level={}, nodeId={}, title={}", alertType, alertLevel, nodeId, title);
                
                // 这里可以添加告警通知逻辑，如发送邮件、短信等
                notifyAlert(alert);
            }
            
            return result;
            
        } catch (Exception e) {
            log.error("创建告警失败: alertType={}, alertLevel={}, nodeId={}, title={}", alertType, alertLevel, nodeId, title, e);
            return false;
        }
    }

    @Override
    public boolean createCpuAlert(String nodeId, double cpuUsage) {
        String title = String.format("节点 %s CPU使用率过高", nodeId);
        String content = String.format("节点 %s 的CPU使用率达到 %.2f%%，超过告警阈值 %.2f%%", 
                                      nodeId, cpuUsage, distributedJudgeConfig.getAlert().getCpuThreshold());
        
        Integer alertLevel = cpuUsage >= 90 ? AlertLevelEnum.CRITICAL.getValue() : AlertLevelEnum.HIGH.getValue();
        
        return createAlert(AlertTypeEnum.CPU_HIGH.getValue(), alertLevel, nodeId, title, content);
    }

    @Override
    public boolean createMemoryAlert(String nodeId, double memoryUsage) {
        String title = String.format("节点 %s 内存使用率过高", nodeId);
        String content = String.format("节点 %s 的内存使用率达到 %.2f%%，超过告警阈值 %.2f%%", 
                                      nodeId, memoryUsage, distributedJudgeConfig.getAlert().getMemoryThreshold());
        
        Integer alertLevel = memoryUsage >= 90 ? AlertLevelEnum.CRITICAL.getValue() : AlertLevelEnum.HIGH.getValue();
        
        return createAlert(AlertTypeEnum.MEMORY_HIGH.getValue(), alertLevel, nodeId, title, content);
    }

    @Override
    public boolean createDiskAlert(String nodeId, double diskUsage) {
        String title = String.format("节点 %s 磁盘使用率过高", nodeId);
        String content = String.format("节点 %s 的磁盘使用率达到 %.2f%%，超过安全阈值", nodeId, diskUsage);
        
        Integer alertLevel = diskUsage >= 95 ? AlertLevelEnum.CRITICAL.getValue() : AlertLevelEnum.MEDIUM.getValue();
        
        return createAlert(AlertTypeEnum.DISK_HIGH.getValue(), alertLevel, nodeId, title, content);
    }

    @Override
    public boolean createQueueAlert(String nodeId, int activeTasks) {
        String title = String.format("节点 %s 任务队列拥堵", nodeId);
        String content = String.format("节点 %s 的活跃任务数达到 %d，超过告警阈值 %d", 
                                      nodeId, activeTasks, distributedJudgeConfig.getAlert().getQueueThreshold());
        
        Integer alertLevel = activeTasks >= distributedJudgeConfig.getMaxQueueSize() * 0.9 ? 
                           AlertLevelEnum.CRITICAL.getValue() : AlertLevelEnum.HIGH.getValue();
        
        return createAlert(AlertTypeEnum.QUEUE_FULL.getValue(), alertLevel, nodeId, title, content);
    }

    @Override
    public boolean createNodeOfflineAlert(String nodeId) {
        String title = String.format("节点 %s 离线", nodeId);
        String content = String.format("节点 %s 已离线，请检查节点状态", nodeId);
        
        return createAlert(AlertTypeEnum.NODE_OFFLINE.getValue(), AlertLevelEnum.HIGH.getValue(), nodeId, title, content);
    }

    @Override
    public boolean createHeartbeatTimeoutAlert(String nodeId) {
        String title = String.format("节点 %s 心跳超时", nodeId);
        String content = String.format("节点 %s 心跳超时，超过 %d 秒未收到心跳信号", 
                                      nodeId, distributedJudgeConfig.getHeartbeatTimeout());
        
        return createAlert(AlertTypeEnum.HEARTBEAT_TIMEOUT.getValue(), AlertLevelEnum.MEDIUM.getValue(), nodeId, title, content);
    }

    @Override
    public boolean createSystemErrorAlert(String title, String content) {
        return createAlert(AlertTypeEnum.SYSTEM_ERROR.getValue(), AlertLevelEnum.HIGH.getValue(), null, title, content);
    }

    private boolean transition(Long id, int status, Long handler, String remark) {
        if (id == null || id <= 0) throw new IllegalArgumentException("告警ID无效");
        return update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<DistributedSystemAlert>()
                .eq("id", id).eq("status", 0).set("status", status).set("handlerId", handler)
                .set("handleTime", new Date()).set("handleNote", remark));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean handleAlert(Long alertId, Long handlerId, String handleNote) {
        return transition(alertId, AlertStatusEnum.HANDLED.getValue(), handlerId, handleNote);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchHandleAlerts(List<Long> alertIds, Long handlerId, String handleNote) {
        if (alertIds == null || alertIds.isEmpty()) return 0;
        return baseMapper.batchUpdateAlertStatus(alertIds, AlertStatusEnum.HANDLED.getValue(), handlerId, handleNote);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean ignoreAlert(Long alertId) { return ignoreAlert(alertId, "手动忽略"); }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean ignoreAlert(Long alertId, String remark) {
        return transition(alertId, AlertStatusEnum.IGNORED.getValue(), null, remark);
    }

    @Override
    public List<Map<String, Object>> getPendingAlertStats() {
        try {
            return this.baseMapper.selectPendingAlertStats();
        } catch (Exception e) {
            log.error("获取未处理告警统计失败", e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<Map<String, Object>> getAlertStatsByTimeRange(Date startTime, Date endTime) {
        try {
            return this.baseMapper.selectAlertStatsByTimeRange(startTime, endTime);
        } catch (Exception e) {
            log.error("获取时间范围告警统计失败: startTime={}, endTime={}", startTime, endTime, e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<Map<String, Object>> getAlertStatsByNodeId(String nodeId) {
        try {
            return this.baseMapper.selectAlertStatsByNodeId(nodeId);
        } catch (Exception e) {
            log.error("获取节点告警统计失败: nodeId={}", nodeId, e);
            return new ArrayList<>();
        }
    }

    @Override
    public boolean shouldCreateAlert(String alertType, String nodeId, int minutes) {
        try {
            int count = this.baseMapper.countSimilarPendingAlerts(alertType, nodeId, minutes);
            return count == 0;
        } catch (Exception e) {
            log.error("检查告警创建条件失败: alertType={}, nodeId={}", alertType, nodeId, e);
            return true; // 出错时允许创建，避免遗漏重要告警
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int autoResolveExpiredAlerts(int hours) {
        Date before = new Date(System.currentTimeMillis() - Math.max(1, hours) * 3600000L);
        return baseMapper.update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<DistributedSystemAlert>()
                .eq("status", 0).lt("createTime", before).set("status", AlertStatusEnum.IGNORED.getValue())
                .set("handleTime", new Date()).set("handleNote", "系统自动忽略（超时）"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchIgnoreAlerts(List<Long> alertIds, String remark) {
        if (alertIds == null || alertIds.isEmpty()) return 0;
        return baseMapper.batchUpdateAlertStatus(alertIds, AlertStatusEnum.IGNORED.getValue(), null, remark);
    }

    /**
     * 发送告警通知
     */
    private void notifyAlert(DistributedSystemAlert alert) {
        try {
            // 这里可以实现各种通知方式
            // 1. 发送邮件
            // 2. 推送到消息队列
            // 3. 调用第三方告警平台API (如钉钉、企业微信等)
            // 4. 写入WebSocket推送给前端
            
            log.debug("告警通知: type={}, level={}, title={}", alert.getAlertType(), alert.getAlertLevel(), alert.getTitle());
            
            // 暂时只记录日志，具体通知逻辑可以后续扩展
            
        } catch (Exception e) {
            log.error("发送告警通知失败: alertId={}", alert.getId(), e);
        }
    }
}