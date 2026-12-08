package com.sjdddd.sojbackend.distributed.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedNodeMonitor;
import com.sjdddd.sojbackend.distributed.service.DistributedJudgeNodeService;
import com.sjdddd.sojbackend.distributed.service.DistributedNodeMonitorService;
import com.sjdddd.sojbackend.mapper.DistributedNodeMonitorMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 节点监控数据服务实现
 */
@Service
@Slf4j
public class DistributedNodeMonitorServiceImpl extends ServiceImpl<DistributedNodeMonitorMapper, DistributedNodeMonitor>
        implements DistributedNodeMonitorService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private DistributedJudgeNodeService distributedJudgeNodeService;

    private static final String NODE_MONITOR_KEY_PREFIX = "distributed:node:monitor:";
    

    @Override
    public boolean saveMonitorData(String nodeId, Double cpuUsage, Double memoryUsage, Double diskUsage,
                                   Integer activeTasks, Integer totalTasks, Integer successTasks,
                                   Integer failedTasks, Integer avgResponseTime) {
        if (StringUtils.isBlank(nodeId)) {
            return false;
        }

        try {
            DistributedNodeMonitor monitor = new DistributedNodeMonitor();
            monitor.setNodeId(nodeId);
            monitor.setCpuUsage(cpuUsage != null ? BigDecimal.valueOf(cpuUsage) : BigDecimal.ZERO);
            monitor.setMemoryUsage(memoryUsage != null ? BigDecimal.valueOf(memoryUsage) : BigDecimal.ZERO);
            monitor.setDiskUsage(diskUsage != null ? BigDecimal.valueOf(diskUsage) : BigDecimal.ZERO);
            monitor.setActiveTasks(activeTasks);
            monitor.setTotalTasks(totalTasks);
            monitor.setSuccessTasks(successTasks);
            monitor.setFailedTasks(failedTasks);
            monitor.setAvgResponseTime(avgResponseTime);
            monitor.setRecordTime(new Date());

            boolean result = this.save(monitor);
            
            if (result) {
                log.debug("保存节点监控数据成功: nodeId={}, cpu={}, memory={}, disk={}, activeTasks={}", 
                         nodeId, cpuUsage, memoryUsage, diskUsage, activeTasks);
            }
            
            return result;
            
        } catch (Exception e) {
            log.error("保存节点监控数据失败: nodeId={}", nodeId, e);
            return false;
        }
    }

    @Override
    public List<DistributedNodeMonitor> getRecentMonitorData(String nodeId, int limit) {
        if (StringUtils.isBlank(nodeId) || limit <= 0) {
            return new ArrayList<>();
        }
        
        try {
            return this.baseMapper.selectRecentByNodeId(nodeId, limit);
        } catch (Exception e) {
            log.error("获取节点最近监控数据失败: nodeId={}, limit={}", nodeId, limit, e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<DistributedNodeMonitor> getMonitorDataByTimeRange(String nodeId, Date startTime, Date endTime) {
        if (StringUtils.isBlank(nodeId) || startTime == null || endTime == null) {
            return new ArrayList<>();
        }
        
        try {
            return this.baseMapper.selectByTimeRange(nodeId, startTime, endTime);
        } catch (Exception e) {
            log.error("获取节点时间范围监控数据失败: nodeId={}, startTime={}, endTime={}", nodeId, startTime, endTime, e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<Map<String, Object>> getRecentMonitorStats() {
        try {
            return this.baseMapper.selectRecentStats();
        } catch (Exception e) {
            log.error("获取节点监控统计失败", e);
            return new ArrayList<>();
        }
    }

    @Override
    public void collectAndPersistMonitorData() {
        try {
            log.debug("开始收集并持久化监控数据...");
            
            // 获取所有在线节点
            List<DistributedJudgeNode> onlineNodes = distributedJudgeNodeService.getOnlineNodes();
            
            for (DistributedJudgeNode node : onlineNodes) {
                String nodeId = node.getNodeId();
                
                try {
                    // 从Redis获取监控数据
                    Map<String, Object> monitorData = getRealtimeMonitorData(nodeId);
                    
                    if (monitorData != null && !monitorData.isEmpty()) {
                        // 解析监控数据
                        Double cpuUsage = parseDouble(monitorData.get("cpuUsage"));
                        Double memoryUsage = parseDouble(monitorData.get("memoryUsage"));
                        Double diskUsage = parseDouble(monitorData.get("diskUsage"));
                        Integer activeTasks = parseInteger(monitorData.get("activeTasks"));
                        
                        // 从统计数据获取任务计数信息
                        Map<String, Object> statsData = monitorData;
                        Integer totalTasks = parseInteger(statsData.get("totalTasks"));
                        Integer successTasks = parseInteger(statsData.get("successTasks"));
                        Integer failedTasks = parseInteger(statsData.get("failedTasks"));
                        Integer avgResponseTime = parseInteger(statsData.get("avgResponseTime"));
                        
                        // 保存到数据库
                        saveMonitorData(nodeId, cpuUsage, memoryUsage, diskUsage, 
                                       activeTasks, totalTasks, successTasks, failedTasks, avgResponseTime);
                    }
                    
                } catch (Exception e) {
                    log.error("收集节点 {} 监控数据失败", nodeId, e);
                }
            }
            
            log.debug("监控数据收集完成，处理了 {} 个节点", onlineNodes.size());
            
        } catch (Exception e) {
            log.error("收集并持久化监控数据失败", e);
        }
    }

    @Override
    public int cleanupExpiredData(int retentionDays) {
        if (retentionDays <= 0) {
            retentionDays = 7; // 默认保留7天
        }
        
        try {
            Calendar calendar = Calendar.getInstance();
            calendar.add(Calendar.DAY_OF_MONTH, -retentionDays);
            Date beforeTime = calendar.getTime();
            
            int deletedCount = this.baseMapper.deleteBeforeTime(beforeTime);
            log.info("清理过期监控数据完成，清理了 {} 条记录（保留 {} 天）", deletedCount, retentionDays);
            
            return deletedCount;
            
        } catch (Exception e) {
            log.error("清理过期监控数据失败", e);
            return 0;
        }
    }

    @Override
    public Map<String, Object> getRealtimeMonitorData(String nodeId) {
        if (StringUtils.isBlank(nodeId)) {
            return new HashMap<>();
        }
        
        try {
            String monitorKey = NODE_MONITOR_KEY_PREFIX + nodeId;
            Map<Object, Object> redisData = stringRedisTemplate.opsForHash().entries(monitorKey);
            
            Map<String, Object> result = new HashMap<>();
            for (Map.Entry<Object, Object> entry : redisData.entrySet()) {
                result.put(entry.getKey().toString(), entry.getValue());
            }
            
            return result;
            
        } catch (Exception e) {
            log.error("获取节点实时监控数据失败: nodeId={}", nodeId, e);
            return new HashMap<>();
        }
    }

    @Override
    public Map<String, Map<String, Object>> getAllRealtimeMonitorData() {
        try {
            Map<String, Map<String, Object>> result = new HashMap<>();
            
            // 获取所有在线节点
            List<DistributedJudgeNode> onlineNodes = distributedJudgeNodeService.getOnlineNodes();
            
            for (DistributedJudgeNode node : onlineNodes) {
                String nodeId = node.getNodeId();
                Map<String, Object> monitorData = getRealtimeMonitorData(nodeId);
                
                if (!monitorData.isEmpty()) {
                    // 添加节点基本信息
                    monitorData.put("nodeName", node.getNodeName());
                    monitorData.put("ipAddress", node.getIpAddress());
                    monitorData.put("port", node.getPort());
                    monitorData.put("status", node.getStatus());
                    
                    result.put(nodeId, monitorData);
                }
            }
            
            return result;
            
        } catch (Exception e) {
            log.error("获取所有节点实时监控数据失败", e);
            return new HashMap<>();
        }
    }

    /**
     * 获取节点统计数据
     */
    private Map<String, Object> getNodeStatsData(String nodeId) {
        try {
            String statsKey = NODE_MONITOR_KEY_PREFIX + nodeId;
            Map<Object, Object> redisData = stringRedisTemplate.opsForHash().entries(statsKey);
            
            Map<String, Object> result = new HashMap<>();
            for (Map.Entry<Object, Object> entry : redisData.entrySet()) {
                result.put(entry.getKey().toString(), entry.getValue());
            }
            
            return result;
            
        } catch (Exception e) {
            log.debug("获取节点统计数据失败: nodeId={}", nodeId);
            return new HashMap<>();
        }
    }

    /**
     * 安全解析Double值
     */
    private Double parseDouble(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return Double.parseDouble(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 安全解析Integer值
     */
    private Integer parseInteger(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}