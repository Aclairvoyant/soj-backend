package com.sjdddd.sojbackend.distributed.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedSystemAlert;
import com.sjdddd.sojbackend.distributed.model.enums.AlertLevelEnum;
import com.sjdddd.sojbackend.distributed.model.enums.AlertStatusEnum;
import com.sjdddd.sojbackend.distributed.model.enums.AlertTypeEnum;
import com.sjdddd.sojbackend.distributed.service.DistributedSystemAlertService;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.service.UserService;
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
 * 分布式告警管理接口
 */
@RestController
@RequestMapping("/distributed/alert")
@Slf4j
@Tag(name = "分布式告警管理")
public class DistributedAlertController {

    @Resource
    private DistributedSystemAlertService distributedSystemAlertService;

    @Resource
    private UserService userService;

    /**
     * 分页获取告警列表
     *
     * @param current     当前页
     * @param pageSize    页大小
     * @param alertType   告警类型（可选）
     * @param alertLevel  告警级别（可选）
     * @param status      状态（可选）
     * @param nodeId      节点ID（可选）
     * @param request     请求
     * @return 告警列表
     */
    @GetMapping("/list")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "分页获取告警列表")
    public BaseResponse<Page<DistributedSystemAlert>> getAlertList(@RequestParam(defaultValue = "1") Long current,
                                                                   @RequestParam(defaultValue = "10") Long pageSize,
                                                                   @RequestParam(required = false) String alertType,
                                                                   @RequestParam(required = false) Integer alertLevel,
                                                                   @RequestParam(required = false) Integer status,
                                                                   @RequestParam(required = false) String nodeId,
                                                                   HttpServletRequest request) {
        if (current == null || current < 1 || pageSize == null || pageSize < 1 || pageSize > 50) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "页大小不能超过50");
        }

        QueryWrapper<DistributedSystemAlert> queryWrapper = new QueryWrapper<>();

        if (StringUtils.isNotBlank(alertType)) {
            queryWrapper.eq("alertType", alertType);
        }
        if (alertLevel != null) {
            queryWrapper.eq("alertLevel", alertLevel);
        }
        if (status != null) {
            queryWrapper.eq("status", status);
        }
        if (StringUtils.isNotBlank(nodeId)) {
            queryWrapper.eq("nodeId", nodeId);
        }

        queryWrapper.orderByDesc("createTime");

        Page<DistributedSystemAlert> alertPage = distributedSystemAlertService.page(new Page<>(current, pageSize), queryWrapper);
        return ResultUtils.success(alertPage);
    }

    /**
     * 获取告警详情
     *
     * @param alertId 告警ID
     * @param request 请求
     * @return 告警详情
     */
    @GetMapping("/{alertId}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取告警详情")
    public BaseResponse<Map<String, Object>> getAlertDetail(@PathVariable Long alertId, HttpServletRequest request) {
        if (alertId == null || alertId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "告警ID不能为空");
        }

        DistributedSystemAlert alert = distributedSystemAlertService.getById(alertId);
        if (alert == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "告警不存在");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("alert", alert);

        // 添加枚举文本
        AlertTypeEnum alertTypeEnum = AlertTypeEnum.getEnumByValue(alert.getAlertType());
        if (alertTypeEnum != null) {
            result.put("alertTypeText", alertTypeEnum.getText());
        }

        AlertLevelEnum alertLevelEnum = AlertLevelEnum.getEnumByValue(alert.getAlertLevel());
        if (alertLevelEnum != null) {
            result.put("alertLevelText", alertLevelEnum.getText());
        }

        AlertStatusEnum alertStatusEnum = AlertStatusEnum.getEnumByValue(alert.getStatus());
        if (alertStatusEnum != null) {
            result.put("statusText", alertStatusEnum.getText());
        }

        // 添加处理人信息
        if (alert.getHandlerId() != null) {
            User handler = userService.getById(alert.getHandlerId());
            if (handler != null) {
                result.put("handlerName", handler.getUserName());
            }
        }

        return ResultUtils.success(result);
    }

    /**
     * 处理告警
     *
     * @param alertId         告警ID
     * @param operationRequest 操作请求
     * @param request         请求
     * @return 处理结果
     */
    @PostMapping("/handle/{alertId}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "处理告警")
    public BaseResponse<String> handleAlert(@PathVariable Long alertId,
                                            @RequestBody(required = false) com.sjdddd.sojbackend.distributed.model.dto.AlertOperationRequest operationRequest,
                                            HttpServletRequest request) {
        if (alertId == null || alertId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "告警ID不能为空");
        }

        String remark = (operationRequest != null && StringUtils.isNotBlank(operationRequest.getRemark())) 
                ? operationRequest.getRemark() : "手动处理";

        User loginUser = userService.getLoginUser(request);
        boolean result = distributedSystemAlertService.handleAlert(alertId, loginUser.getId(), remark);

        if (result) {
            return ResultUtils.success("告警处理成功");
        } else {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "告警处理失败");
        }
    }

    /**
     * 批量处理告警
     *
     * @param batchRequest 批量操作请求
     * @param request      请求
     * @return 处理结果
     */
    @PostMapping("/batch/handle")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "批量处理告警")
    public BaseResponse<String> batchHandleAlerts(@RequestBody com.sjdddd.sojbackend.distributed.model.dto.BatchAlertRequest batchRequest,
                                                  HttpServletRequest request) {
        if (batchRequest == null || batchRequest.getAlertIds() == null || batchRequest.getAlertIds().isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "告警ID列表不能为空");
        }

        if (batchRequest.getAlertIds().size() > 100) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "批量处理数量不能超过100个");
        }

        User loginUser = userService.getLoginUser(request);
        int successCount = distributedSystemAlertService.batchHandleAlerts(
                batchRequest.getAlertIds(), 
                loginUser.getId(), 
                batchRequest.getRemark() != null ? batchRequest.getRemark() : "批量处理"
        );

        return ResultUtils.success("成功处理" + successCount + "个告警");
    }

    /**
     * 批量忽略告警
     *
     * @param batchRequest 批量操作请求
     * @param request      请求
     * @return 处理结果
     */
    @PostMapping("/batch/ignore")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "批量忽略告警")
    public BaseResponse<String> batchIgnoreAlerts(@RequestBody com.sjdddd.sojbackend.distributed.model.dto.BatchAlertRequest batchRequest,
                                                  HttpServletRequest request) {
        if (batchRequest == null || batchRequest.getAlertIds() == null || batchRequest.getAlertIds().isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "告警ID列表不能为空");
        }

        if (batchRequest.getAlertIds().size() > 100) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "批量忽略数量不能超过100个");
        }

        int successCount = distributedSystemAlertService.batchIgnoreAlerts(
                batchRequest.getAlertIds(),
                batchRequest.getRemark() != null ? batchRequest.getRemark() : "批量忽略"
        );

        return ResultUtils.success("成功忽略" + successCount + "个告警");
    }

    /**
     * 忽略告警
     *
     * @param alertId         告警ID
     * @param operationRequest 操作请求
     * @param request         请求
     * @return 操作结果
     */
    @PostMapping("/ignore/{alertId}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "忽略告警")
    public BaseResponse<String> ignoreAlert(@PathVariable Long alertId,
                                            @RequestBody(required = false) com.sjdddd.sojbackend.distributed.model.dto.AlertOperationRequest operationRequest,
                                            HttpServletRequest request) {
        if (alertId == null || alertId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "告警ID不能为空");
        }

        // 可以选择性地传递忽略原因
        String remark = (operationRequest != null && StringUtils.isNotBlank(operationRequest.getRemark())) 
                ? operationRequest.getRemark() : null;

        boolean result = distributedSystemAlertService.ignoreAlert(alertId, remark);

        if (result) {
            return ResultUtils.success("告警已忽略");
        } else {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "忽略告警失败");
        }
    }

    /**
     * 获取告警统计数据
     *
     * @param request 请求
     * @return 统计数据
     */
    @GetMapping("/stats")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取告警统计数据")
    public BaseResponse<Map<String, Object>> getAlertStats(HttpServletRequest request) {
        try {
            List<Map<String, Object>> pendingStats = distributedSystemAlertService.getPendingAlertStats();

            // 计算总告警数
            int totalPendingAlerts = 0;
            Map<String, Integer> levelStats = new HashMap<>();

            for (Map<String, Object> stat : pendingStats) {
                Object countObj = stat.get("count");
                Object levelObj = stat.get("alertLevel");

                if (countObj != null && levelObj != null) {
                    int count = ((Number) countObj).intValue();
                    String level = levelObj.toString();

                    totalPendingAlerts += count;
                    levelStats.put(level, count);
                }
            }

            Map<String, Object> result = new HashMap<>();
            result.put("totalPendingAlerts", totalPendingAlerts);
            result.put("levelStats", levelStats);
            result.put("pendingStats", pendingStats);
            result.put("total", distributedSystemAlertService.count());
            result.put("pendingCount", totalPendingAlerts);
            result.put("unhandledCount", totalPendingAlerts);
            result.put("handledCount", distributedSystemAlertService.count(new QueryWrapper<DistributedSystemAlert>().eq("status", 1)));
            result.put("ignoredCount", distributedSystemAlertService.count(new QueryWrapper<DistributedSystemAlert>().eq("status", 2)));
            Date today = Date.from(java.time.LocalDate.now(java.time.ZoneId.of("Asia/Shanghai")).atStartOfDay(java.time.ZoneId.of("Asia/Shanghai")).toInstant());
            result.put("todayCount", distributedSystemAlertService.count(new QueryWrapper<DistributedSystemAlert>().ge("createTime", today)));
            result.put("timestamp", System.currentTimeMillis());

            return ResultUtils.success(result);

        } catch (Exception e) {
            log.error("获取告警统计数据失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取统计数据失败");
        }
    }

    /**
     * 获取时间范围内的告警统计
     *
     * @param startTime 开始时间
     * @param endTime   结束时间
     * @param request   请求
     * @return 统计数据
     */
    @GetMapping("/stats/range")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取时间范围内的告警统计")
    public BaseResponse<List<Map<String, Object>>> getAlertStatsByTimeRange(@RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") Date startTime,
                                                                            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") Date endTime,
                                                                            HttpServletRequest request) {
        if (startTime == null || endTime == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "开始时间和结束时间不能为空");
        }

        if (startTime.after(endTime)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "开始时间不能晚于结束时间");
        }

        // 限制查询时间范围不超过30天
        long timeDiff = endTime.getTime() - startTime.getTime();
        long maxDays = 30 * 24 * 60 * 60 * 1000L; // 30天的毫秒数
        if (timeDiff > maxDays) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "查询时间范围不能超过30天");
        }

        try {
            List<Map<String, Object>> stats = distributedSystemAlertService.getAlertStatsByTimeRange(startTime, endTime);
            return ResultUtils.success(stats);

        } catch (Exception e) {
            log.error("获取时间范围告警统计失败: startTime={}, endTime={}", startTime, endTime, e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取统计数据失败");
        }
    }

    /**
     * 获取节点告警统计
     *
     * @param nodeId  节点ID
     * @param request 请求
     * @return 统计数据
     */
    @GetMapping("/stats/node/{nodeId}")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取节点告警统计")
    public BaseResponse<List<Map<String, Object>>> getAlertStatsByNodeId(@PathVariable String nodeId, HttpServletRequest request) {
        if (StringUtils.isBlank(nodeId)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "节点ID不能为空");
        }

        try {
            List<Map<String, Object>> stats = distributedSystemAlertService.getAlertStatsByNodeId(nodeId);
            return ResultUtils.success(stats);

        } catch (Exception e) {
            log.error("获取节点告警统计失败: nodeId={}", nodeId, e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取统计数据失败");
        }
    }

    /**
     * 创建测试告警
     *
     * @param testAlertRequest 测试告警请求
     * @param request          请求
     * @return 创建结果
     */
    @PostMapping("/test/create")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "创建测试告警")
    public BaseResponse<String> createTestAlert(@RequestBody com.sjdddd.sojbackend.distributed.model.dto.CreateTestAlertRequest testAlertRequest,
                                                HttpServletRequest request) {
        if (testAlertRequest == null || testAlertRequest.getAlertLevel() == null || StringUtils.isBlank(testAlertRequest.getAlertType())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "告警级别和类型不能为空");
        }

        if (AlertTypeEnum.getEnumByValue(testAlertRequest.getAlertType()) == null || AlertLevelEnum.getEnumByValue(testAlertRequest.getAlertLevel()) == null)
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "告警类型或级别无效");
        // 根据告警级别和类型生成测试告警内容
        String title = generateTestAlertTitle(testAlertRequest.getAlertLevel(), testAlertRequest.getAlertType());
        String content = generateTestAlertContent(testAlertRequest.getAlertLevel(), testAlertRequest.getAlertType());

        boolean result = distributedSystemAlertService.createAlert(
                testAlertRequest.getAlertType(),
                testAlertRequest.getAlertLevel(),
                "test-node",
                title,
                content
        );

        if (result) {
            return ResultUtils.success("测试告警创建成功");
        } else {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "告警已存在或创建失败");
        }
    }

    /**
     * 生成测试告警标题
     */
    private String generateTestAlertTitle(Integer alertLevel, String alertType) {
        String levelText = "";
        switch (alertLevel) {
            case 1: levelText = "信息"; break;
            case 2: levelText = "警告"; break;
            case 3: levelText = "错误"; break;
            case 4: levelText = "严重"; break;
            default: levelText = "未知"; break;
        }
        
        return String.format("[测试告警] %s级别%s告警", levelText, alertType);
    }

    /**
     * 生成测试告警内容
     */
    private String generateTestAlertContent(Integer alertLevel, String alertType) {
        return String.format("这是一个用于测试的%s类型告警，级别为%d，创建时间：%s", 
                alertType, alertLevel, new Date().toString());
    }

    /**
     * 获取告警类型和级别的枚举值
     *
     * @param request 请求
     * @return 枚举值
     */
    @GetMapping("/enums")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取告警枚举值")
    public BaseResponse<Map<String, Object>> getAlertEnums(HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();

        // 告警类型
        Map<String, String> alertTypes = new HashMap<>();
        for (AlertTypeEnum type : AlertTypeEnum.values()) {
            alertTypes.put(type.getValue(), type.getText());
        }
        result.put("alertTypes", alertTypes);

        // 告警级别
        Map<String, String> alertLevels = new HashMap<>();
        for (AlertLevelEnum level : AlertLevelEnum.values()) {
            alertLevels.put(level.getValue().toString(), level.getText());
        }
        result.put("alertLevels", alertLevels);

        // 告警状态
        Map<String, String> alertStatuses = new HashMap<>();
        for (AlertStatusEnum status : AlertStatusEnum.values()) {
            alertStatuses.put(status.getValue().toString(), status.getText());
        }
        result.put("alertStatuses", alertStatuses);

        return ResultUtils.success(result);
    }

}
