package com.sjdddd.sojbackend.distributed.controller;

import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedNodeMonitor;
import com.sjdddd.sojbackend.distributed.service.DistributedJudgeNodeService;
import com.sjdddd.sojbackend.distributed.service.DistributedNodeMonitorService;
import com.sjdddd.sojbackend.exception.BusinessException;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;

/**
 * 分布式监控数据接口
 */
@RestController
@RequestMapping("/distributed/monitor")
@Slf4j
@Tag(name = "分布式监控数据管理")
public class DistributedMonitorController {

    @Resource
    private DistributedNodeMonitorService distributedNodeMonitorService;

    @Resource
    private DistributedJudgeNodeService distributedJudgeNodeService;

    /**
     * 获取所有节点的实时监控数据
     *
     * @param request 请求
     * @return 实时监控数据
     */
    @GetMapping("/realtime")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取所有节点实时监控数据")
    public BaseResponse<Map<String, Object>> getRealtimeMonitorData(HttpServletRequest request) {
        try {
            Map<String, Map<String, Object>> allMonitorData = distributedNodeMonitorService.getAllRealtimeMonitorData();

            Map<String, Object> result = new HashMap<>();
            result.put("nodes", allMonitorData);
            result.put("nodeCount", allMonitorData.size());
            result.put("timestamp", System.currentTimeMillis());

            return ResultUtils.success(result);

        } catch (Exception e) {
            log.error("获取实时监控数据失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取监控数据失败");
        }
    }

    /**
     * 获取指定节点的实时监控数据
     *
     * @param nodeId  节点ID
     * @param request 请求
     * @return 实时监控数据
     */
    @GetMapping("/realtime/{nodeId}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取指定节点实时监控数据")
    public BaseResponse<Map<String, Object>> getNodeRealtimeMonitorData(@PathVariable String nodeId, HttpServletRequest request) {
        if (StringUtils.isBlank(nodeId)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "节点ID不能为空");
        }

        try {
            Map<String, Object> monitorData = distributedNodeMonitorService.getRealtimeMonitorData(nodeId);

            Map<String, Object> result = new HashMap<>();
            result.put("nodeId", nodeId);
            result.put("monitorData", monitorData);
            result.put("timestamp", System.currentTimeMillis());

            return ResultUtils.success(result);

        } catch (Exception e) {
            log.error("获取节点实时监控数据失败: nodeId={}", nodeId, e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取节点监控数据失败");
        }
    }

    /**
     * 获取节点历史监控数据
     *
     * @param nodeId  节点ID
     * @param limit   数量限制
     * @param request 请求
     * @return 历史监控数据
     */
    @GetMapping("/history/{nodeId}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取节点历史监控数据")
    public BaseResponse<List<DistributedNodeMonitor>> getNodeHistoryMonitorData(@PathVariable String nodeId,
                                                                                @RequestParam(defaultValue = "100") Integer limit,
                                                                                HttpServletRequest request) {
        if (StringUtils.isBlank(nodeId)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "节点ID不能为空");
        }

        if (limit == null || limit <= 0 || limit > 1000) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "数量限制必须在1-1000之间");
        }

        try {
            List<DistributedNodeMonitor> historyData = distributedNodeMonitorService.getRecentMonitorData(nodeId, limit);
            return ResultUtils.success(historyData);

        } catch (Exception e) {
            log.error("获取节点历史监控数据失败: nodeId={}, limit={}", nodeId, limit, e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取历史监控数据失败");
        }
    }

    /**
     * 获取指定时间范围的监控数据
     *
     * @param nodeId    节点ID
     * @param startTime 开始时间
     * @param endTime   结束时间
     * @param request   请求
     * @return 监控数据
     */
    @GetMapping("/range/{nodeId}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取指定时间范围的监控数据")
    public BaseResponse<List<DistributedNodeMonitor>> getMonitorDataByTimeRange(@PathVariable String nodeId,
                                                                                @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") Date startTime,
                                                                                @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") Date endTime,
                                                                                HttpServletRequest request) {
        if (StringUtils.isBlank(nodeId)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "节点ID不能为空");
        }

        if (startTime == null || endTime == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "开始时间和结束时间不能为空");
        }

        if (startTime.after(endTime)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "开始时间不能晚于结束时间");
        }

        // 限制查询时间范围不超过7天
        long timeDiff = endTime.getTime() - startTime.getTime();
        long maxDays = 7 * 24 * 60 * 60 * 1000L; // 7天的毫秒数
        if (timeDiff > maxDays) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "查询时间范围不能超过7天");
        }

        try {
            List<DistributedNodeMonitor> rangeData = distributedNodeMonitorService.getMonitorDataByTimeRange(nodeId, startTime, endTime);
            return ResultUtils.success(rangeData);

        } catch (Exception e) {
            log.error("获取时间范围监控数据失败: nodeId={}, startTime={}, endTime={}", nodeId, startTime, endTime, e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取监控数据失败");
        }
    }

    /**
     * 获取监控统计数据
     *
     * @param request 请求
     * @return 统计数据
     */
    @GetMapping("/stats")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取监控统计数据")
    public BaseResponse<Map<String, Object>> getMonitorStats(HttpServletRequest request) {
        try {
            List<Map<String, Object>> recentStats = distributedNodeMonitorService.getRecentMonitorStats();

            // 计算汇总统计
            int totalActiveNodes = recentStats.size();
            int totalActiveTasks = 0;
            double avgCpuUsage = 0.0;
            double avgMemoryUsage = 0.0;
            double avgDiskUsage = 0.0;

            for (Map<String, Object> stat : recentStats) {
                Object activeTasksObj = stat.get("totalActiveTasks");
                if (activeTasksObj != null) {
                    totalActiveTasks += ((Number) activeTasksObj).intValue();
                }

                Object cpuObj = stat.get("avgCpuUsage");
                if (cpuObj != null) {
                    avgCpuUsage += Double.parseDouble(cpuObj.toString());
                }

                Object memoryObj = stat.get("avgMemoryUsage");
                if (memoryObj != null) {
                    avgMemoryUsage += Double.parseDouble(memoryObj.toString());
                }

                Object diskObj = stat.get("avgDiskUsage");
                if (diskObj != null) {
                    avgDiskUsage += Double.parseDouble(diskObj.toString());
                }
            }

            if (totalActiveNodes > 0) {
                avgCpuUsage /= totalActiveNodes;
                avgMemoryUsage /= totalActiveNodes;
                avgDiskUsage /= totalActiveNodes;
            }

            Map<String, Object> result = new HashMap<>();
            result.put("totalActiveNodes", totalActiveNodes);
            result.put("totalActiveTasks", totalActiveTasks);
            result.put("avgCpuUsage", Math.round(avgCpuUsage * 100.0) / 100.0);
            result.put("avgMemoryUsage", Math.round(avgMemoryUsage * 100.0) / 100.0);
            result.put("avgDiskUsage", Math.round(avgDiskUsage * 100.0) / 100.0);
            result.put("nodeStats", recentStats);
            result.put("timestamp", System.currentTimeMillis());

            return ResultUtils.success(result);

        } catch (Exception e) {
            log.error("获取监控统计数据失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取统计数据失败");
        }
    }

    /**
     * 手动触发监控数据收集
     *
     * @param request 请求
     * @return 操作结果
     */
    @PostMapping("/collect")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "手动触发监控数据收集")
    public BaseResponse<String> manualCollectMonitorData(HttpServletRequest request) {
        try {
            distributedNodeMonitorService.collectAndPersistMonitorData();
            return ResultUtils.success("监控数据收集任务已执行");

        } catch (Exception e) {
            log.error("手动触发监控数据收集失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "监控数据收集失败");
        }
    }

    /**
     * 清理过期监控数据
     *
     * @param retentionDays 保留天数
     * @param request       请求
     * @return 清理结果
     */
    @PostMapping("/cleanup")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "清理过期监控数据")
    public BaseResponse<Map<String, Object>> cleanupExpiredData(@RequestParam(defaultValue = "7") Integer retentionDays,
                                                                HttpServletRequest request) {
        if (retentionDays == null || retentionDays <= 0 || retentionDays > 30) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "保留天数必须在1-30之间");
        }

        try {
            int deletedCount = distributedNodeMonitorService.cleanupExpiredData(retentionDays);

            Map<String, Object> result = new HashMap<>();
            result.put("deletedCount", deletedCount);
            result.put("retentionDays", retentionDays);
            result.put("message", String.format("已清理 %d 条过期监控数据，保留最近 %d 天的数据", deletedCount, retentionDays));

            return ResultUtils.success(result);

        } catch (Exception e) {
            log.error("清理过期监控数据失败: retentionDays={}", retentionDays, e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "清理过期数据失败");
        }
    }
}
