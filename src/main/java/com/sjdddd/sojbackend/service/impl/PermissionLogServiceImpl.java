package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.mapper.PermissionOperationLogMapper;
import com.sjdddd.sojbackend.mapper.UserMapper;
import com.sjdddd.sojbackend.model.dto.permission.PermissionOperationLogQueryRequest;
import com.sjdddd.sojbackend.model.entity.PermissionOperationLog;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.vo.permission.PermissionOperationLogVO;
import com.sjdddd.sojbackend.service.PermissionLogService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 权限操作日志服务实现类
 *
 * @author sjdddd
 */
@Service
@Slf4j
public class PermissionLogServiceImpl extends ServiceImpl<PermissionOperationLogMapper, PermissionOperationLog>
        implements PermissionLogService {

    @Resource
    private PermissionOperationLogMapper permissionOperationLogMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private ObjectMapper objectMapper;

    // 敏感字段列表
    private static final Set<String> SENSITIVE_FIELDS = new HashSet<>(Arrays.asList(
        "password", "userPassword", "checkPassword", "accessKey", "secretKey", "token"
    ));

    @Override
    public Long recordOperationLog(Long operatorId, String operatorName, String operationType,
                                  String targetType, Long targetId, String targetName,
                                  Map<String, Object> operationDetails, Boolean operationResult,
                                  String errorMessage, String clientIp, String userAgent) {
        try {
            PermissionOperationLog logEntity = new PermissionOperationLog();
            logEntity.setOperatorId(operatorId);
            logEntity.setOperatorName(operatorName);
            logEntity.setOperationType(operationType);
            logEntity.setTargetType(targetType);
            logEntity.setTargetId(targetId);
            logEntity.setTargetName(targetName);
            logEntity.setOperationResult(operationResult ? 1 : 0);
            logEntity.setErrorMessage(errorMessage);
            logEntity.setClientIp(clientIp);
            logEntity.setUserAgent(userAgent);
            logEntity.setCreateTime(new Date());

            // 脱敏处理操作详情
            if (operationDetails != null) {
                Map<String, Object> desensitizedDetails = desensitizeOperationDetails(operationDetails);
                try {
                    logEntity.setOperationDetails(objectMapper.writeValueAsString(desensitizedDetails));
                } catch (JsonProcessingException e) {
                    log.error("序列化操作详情失败", e);
                    logEntity.setOperationDetails("{}");
                }
            }

            int result = permissionOperationLogMapper.insert(logEntity);
            return result > 0 ? logEntity.getId() : null;

        } catch (Exception e) {
            log.error("记录操作日志失败", e);
            return null;
        }
    }

    @Override
    @Async
    public void recordOperationLogAsync(Long operatorId, String operatorName, String operationType,
                                       String targetType, Long targetId, String targetName,
                                       Map<String, Object> operationDetails, Boolean operationResult,
                                       String errorMessage, String clientIp, String userAgent) {
        recordOperationLog(operatorId, operatorName, operationType, targetType, targetId, targetName,
                          operationDetails, operationResult, errorMessage, clientIp, userAgent);
    }

    @Override
    public Long recordRoleChangeLog(Long operatorId, Long targetUserId, String oldRoleCode,
                                   String newRoleCode, String reason, String clientIp) {
        try {
            User operator = userMapper.selectById(operatorId);
            User targetUser = userMapper.selectById(targetUserId);

            String operatorName = operator != null ? operator.getUserName() : "未知用户";
            String targetName = targetUser != null ? targetUser.getUserName() : "未知用户";

            Map<String, Object> details = new HashMap<>();
            details.put("oldRoleCode", oldRoleCode);
            details.put("newRoleCode", newRoleCode);
            details.put("reason", reason);

            return recordOperationLog(operatorId, operatorName, "CHANGE_ROLE", "user",
                                    targetUserId, targetName, details, true, null, clientIp, null);

        } catch (Exception e) {
            log.error("记录角色变更日志失败", e);
            return null;
        }
    }

    @Override
    public Long recordPermissionConfigLog(Long operatorId, Long roleId, String operationType,
                                         Map<String, Object> permissionChanges, String clientIp) {
        try {
            User operator = userMapper.selectById(operatorId);
            String operatorName = operator != null ? operator.getUserName() : "未知用户";

            return recordOperationLog(operatorId, operatorName, operationType, "role",
                                    roleId, "角色权限", permissionChanges, true, null, clientIp, null);

        } catch (Exception e) {
            log.error("记录权限配置日志失败", e);
            return null;
        }
    }

    @Override
    public Long recordResourcePermissionLog(Long operatorId, Long targetUserId, String resourceType,
                                           Long resourceId, String actionCode, String operationType,
                                           String clientIp) {
        try {
            User operator = userMapper.selectById(operatorId);
            User targetUser = userMapper.selectById(targetUserId);

            String operatorName = operator != null ? operator.getUserName() : "未知用户";
            String targetName = targetUser != null ? targetUser.getUserName() : "未知用户";

            Map<String, Object> details = new HashMap<>();
            details.put("resourceType", resourceType);
            details.put("resourceId", resourceId);
            details.put("actionCode", actionCode);

            return recordOperationLog(operatorId, operatorName, operationType, "resource_permission",
                                    targetUserId, targetName, details, true, null, clientIp, null);

        } catch (Exception e) {
            log.error("记录资源权限日志失败", e);
            return null;
        }
    }

    @Override
    public IPage<PermissionOperationLogVO> getOperationLogPage(PermissionOperationLogQueryRequest queryRequest) {
        if (queryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "查询参数不能为空");
        }

        try {
            QueryWrapper<PermissionOperationLog> queryWrapper = buildQueryWrapper(queryRequest);

            Page<PermissionOperationLog> page = new Page<>(queryRequest.getCurrent(), queryRequest.getPageSize());
            IPage<PermissionOperationLog> logPage = permissionOperationLogMapper.selectPage(page, queryWrapper);

            // 转换为VO
            IPage<PermissionOperationLogVO> result = logPage.convert(this::convertToVO);

            return result;

        } catch (Exception e) {
            log.error("分页查询操作日志失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "查询操作日志失败");
        }
    }

    @Override
    public IPage<PermissionOperationLogVO> getLogsByOperator(Long operatorId, LocalDateTime startTime,
                                                            LocalDateTime endTime, long current, long size) {
        try {
            QueryWrapper<PermissionOperationLog> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("operatorId", operatorId);

            if (startTime != null) {
                queryWrapper.ge("createTime", startTime);
            }
            if (endTime != null) {
                queryWrapper.le("createTime", endTime);
            }

            queryWrapper.orderByDesc("createTime");

            Page<PermissionOperationLog> page = new Page<>(current, size);
            IPage<PermissionOperationLog> logPage = permissionOperationLogMapper.selectPage(page, queryWrapper);

            return logPage.convert(this::convertToVO);

        } catch (Exception e) {
            log.error("根据操作人查询日志失败, operatorId: {}", operatorId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "查询操作日志失败");
        }
    }

    @Override
    public IPage<PermissionOperationLogVO> getLogsByTarget(Long targetUserId, String operationType,
                                                          LocalDateTime startTime, LocalDateTime endTime,
                                                          long current, long size) {
        try {
            QueryWrapper<PermissionOperationLog> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("targetId", targetUserId).eq("targetType", "user");

            if (StringUtils.isNotBlank(operationType)) {
                queryWrapper.eq("operationType", operationType);
            }
            if (startTime != null) {
                queryWrapper.ge("createTime", startTime);
            }
            if (endTime != null) {
                queryWrapper.le("createTime", endTime);
            }

            queryWrapper.orderByDesc("createTime");

            Page<PermissionOperationLog> page = new Page<>(current, size);
            IPage<PermissionOperationLog> logPage = permissionOperationLogMapper.selectPage(page, queryWrapper);

            return logPage.convert(this::convertToVO);

        } catch (Exception e) {
            log.error("根据目标用户查询日志失败, targetUserId: {}", targetUserId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "查询操作日志失败");
        }
    }

    @Override
    public Map<String, Object> getOperationStatistics(LocalDateTime startTime, LocalDateTime endTime) {
        try {
            Map<String, Object> statistics = new HashMap<>();

            QueryWrapper<PermissionOperationLog> queryWrapper = new QueryWrapper<>();
            if (startTime != null) {
                queryWrapper.ge("createTime", startTime);
            }
            if (endTime != null) {
                queryWrapper.le("createTime", endTime);
            }

            // 总操作数
            Long totalOperations = permissionOperationLogMapper.selectCount(queryWrapper);
            statistics.put("totalOperations", totalOperations);

            // 成功操作数
            QueryWrapper<PermissionOperationLog> successWrapper = queryWrapper.clone();
            successWrapper.eq("operationResult", 1);
            Long successOperations = permissionOperationLogMapper.selectCount(successWrapper);
            statistics.put("successOperations", successOperations);

            // 失败操作数
            statistics.put("failedOperations", totalOperations - successOperations);

            // 按操作类型统计
            List<PermissionOperationLog> logs = permissionOperationLogMapper.selectList(queryWrapper);
            Map<String, Long> operationTypeStats = logs.stream()
                .collect(Collectors.groupingBy(
                    PermissionOperationLog::getOperationType,
                    Collectors.counting()
                ));
            statistics.put("operationTypeStats", operationTypeStats);

            // 活跃操作人统计（前10）
            Map<String, Long> operatorStats = logs.stream()
                .collect(Collectors.groupingBy(
                    PermissionOperationLog::getOperatorName,
                    Collectors.counting()
                ))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .collect(Collectors.toMap(
                    Map.Entry::getKey,
                    Map.Entry::getValue,
                    (e1, e2) -> e1,
                    LinkedHashMap::new
                ));
            statistics.put("activeOperators", operatorStats);

            return statistics;

        } catch (Exception e) {
            log.error("获取操作统计失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "获取操作统计失败");
        }
    }

    @Override
    public String exportOperationLogs(PermissionOperationLogQueryRequest queryRequest, String format) {
        try {
            QueryWrapper<PermissionOperationLog> queryWrapper = buildQueryWrapper(queryRequest);
            List<PermissionOperationLog> logs = permissionOperationLogMapper.selectList(queryWrapper);

            String fileName = "operation_logs_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            String filePath;

            switch (format.toLowerCase()) {
                case "csv":
                    filePath = exportToCsv(logs, fileName);
                    break;
                case "excel":
                    filePath = exportToExcel(logs, fileName);
                    break;
                default:
                    throw new BusinessException(ErrorCode.PARAMS_ERROR, "不支持的导出格式");
            }

            return filePath;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("导出操作日志失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "导出操作日志失败");
        }
    }

    @Override
    public int cleanExpiredLogs(int retentionDays) {
        try {
            LocalDateTime expireTime = LocalDateTime.now().minusDays(retentionDays);

            QueryWrapper<PermissionOperationLog> queryWrapper = new QueryWrapper<>();
            queryWrapper.lt("createTime", expireTime);

            int deletedCount = permissionOperationLogMapper.delete(queryWrapper);

            log.info("清理过期日志完成, 删除记录数: {}, 保留天数: {}", deletedCount, retentionDays);

            return deletedCount;

        } catch (Exception e) {
            log.error("清理过期日志失败", e);
            return 0;
        }
    }

    @Override
    public List<PermissionOperationLogVO> getSensitiveOperationLogs(int days) {
        try {
            LocalDateTime startTime = LocalDateTime.now().minusDays(days);

            QueryWrapper<PermissionOperationLog> queryWrapper = new QueryWrapper<>();
            queryWrapper.ge("createTime", startTime);
            queryWrapper.in("operationType", "CREATE_ROLE", "DELETE_ROLE", "CHANGE_ROLE",
                           "CONFIGURE_PERMISSION", "GRANT_RESOURCE_PERMISSION");
            queryWrapper.orderByDesc("createTime");

            List<PermissionOperationLog> logs = permissionOperationLogMapper.selectList(queryWrapper);

            return logs.stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("获取敏感操作日志失败", e);
            return Collections.emptyList();
        }
    }

    @Override
    public Map<String, Object> checkLogIntegrity(LocalDateTime startTime, LocalDateTime endTime) {
        try {
            Map<String, Object> result = new HashMap<>();

            QueryWrapper<PermissionOperationLog> queryWrapper = new QueryWrapper<>();
            if (startTime != null) {
                queryWrapper.ge("createTime", startTime);
            }
            if (endTime != null) {
                queryWrapper.le("createTime", endTime);
            }

            List<PermissionOperationLog> logs = permissionOperationLogMapper.selectList(queryWrapper);

            // 检查日志完整性
            int totalLogs = logs.size();
            int validLogs = 0;
            List<String> integrity_issues = new ArrayList<>();

            for (PermissionOperationLog log : logs) {
                boolean isValid = true;
                List<String> issues = new ArrayList<>();

                // 检查必要字段
                if (log.getOperatorId() == null) {
                    issues.add("操作人ID为空");
                    isValid = false;
                }
                if (StringUtils.isBlank(log.getOperationType())) {
                    issues.add("操作类型为空");
                    isValid = false;
                }
                if (log.getOperationResult() == null) {
                    issues.add("操作结果为空");
                    isValid = false;
                }

                if (isValid) {
                    validLogs++;
                } else {
                    integrity_issues.add("日志ID: " + log.getId() + ", 问题: " + String.join(", ", issues));
                }
            }

            result.put("totalLogs", totalLogs);
            result.put("validLogs", validLogs);
            result.put("invalidLogs", totalLogs - validLogs);
            result.put("integrityRate", totalLogs == 0 ? 100.0 : (double) validLogs / totalLogs * 100);
            result.put("issues", integrity_issues);

            return result;

        } catch (Exception e) {
            log.error("检查日志完整性失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "检查日志完整性失败");
        }
    }

    @Override
    public Map<String, Object> desensitizeOperationDetails(Map<String, Object> operationDetails) {
        if (operationDetails == null || operationDetails.isEmpty()) {
            return operationDetails;
        }

        Map<String, Object> desensitized = new HashMap<>();

        for (Map.Entry<String, Object> entry : operationDetails.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (SENSITIVE_FIELDS.contains(key.toLowerCase())) {
                desensitized.put(key, "***");
            } else if (value instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nestedMap = (Map<String, Object>) value;
                desensitized.put(key, desensitizeOperationDetails(nestedMap));
            } else {
                desensitized.put(key, value);
            }
        }

        return desensitized;
    }

    @Override
    public List<PermissionOperationLogVO> getUserPermissionHistory(Long userId, int days) {
        try {
            LocalDateTime startTime = LocalDateTime.now().minusDays(days);

            QueryWrapper<PermissionOperationLog> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("targetId", userId).eq("targetType", "user");
            queryWrapper.ge("createTime", startTime);
            queryWrapper.orderByDesc("createTime");

            List<PermissionOperationLog> logs = permissionOperationLogMapper.selectList(queryWrapper);

            return logs.stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("获取用户权限历史失败, userId: {}", userId, e);
            return Collections.emptyList();
        }
    }

    @Override
    public int batchRecordLogs(List<PermissionOperationLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return 0;
        }

        try {
            int successCount = 0;
            for (PermissionOperationLog log : logs) {
                int result = permissionOperationLogMapper.insert(log);
                if (result > 0) {
                    successCount++;
                }
            }
            return successCount;

        } catch (Exception e) {
            log.error("批量记录日志失败", e);
            return 0;
        }
    }

    // 私有辅助方法

    private QueryWrapper<PermissionOperationLog> buildQueryWrapper(PermissionOperationLogQueryRequest queryRequest) {
        QueryWrapper<PermissionOperationLog> queryWrapper = new QueryWrapper<>();

        if (queryRequest.getOperatorId() != null) {
            queryWrapper.eq("operatorId", queryRequest.getOperatorId());
        }
        if (StringUtils.isNotBlank(queryRequest.getOperationType())) {
            queryWrapper.eq("operationType", queryRequest.getOperationType());
        }
        if (StringUtils.isNotBlank(queryRequest.getTargetType())) {
            queryWrapper.eq("targetType", queryRequest.getTargetType());
        }
        if (queryRequest.getOperationResult() != null) {
            queryWrapper.eq("operationResult", queryRequest.getOperationResult());
        }
        if (queryRequest.getStartTime() != null) {
            queryWrapper.ge("createTime", queryRequest.getStartTime());
        }
        if (queryRequest.getEndTime() != null) {
            queryWrapper.le("createTime", queryRequest.getEndTime());
        }

        queryWrapper.orderByDesc("createTime");

        return queryWrapper;
    }

    private PermissionOperationLogVO convertToVO(PermissionOperationLog operationLog) {
        PermissionOperationLogVO vo = new PermissionOperationLogVO();
        BeanUtils.copyProperties(operationLog, vo);

        // 转换操作结果
        vo.setOperationResult(operationLog.getOperationResult());

        // 解析操作详情
        if (StringUtils.isNotBlank(operationLog.getOperationDetails())) {
            try {
                Map<String, Object> details = objectMapper.readValue(operationLog.getOperationDetails(), Map.class);
                vo.setOperationDetailsMap(details);
            } catch (JsonProcessingException e) {
                log.warn("解析操作详情失败, logId: {}", operationLog.getId(), e);
                vo.setOperationDetailsMap(Collections.emptyMap());
            }
        }

        return vo;
    }

    private String exportToCsv(List<PermissionOperationLog> logs, String fileName) throws IOException {
        String filePath = "/tmp/" + fileName + ".csv";

        try (FileWriter writer = new FileWriter(filePath)) {
            // 写入CSV头部
            writer.append("ID,操作人,操作类型,目标类型,目标名称,操作结果,操作时间,客户端IP\n");

            // 写入数据
            for (PermissionOperationLog log : logs) {
                writer.append(String.valueOf(log.getId())).append(",");
                writer.append(log.getOperatorName()).append(",");
                writer.append(log.getOperationType()).append(",");
                writer.append(log.getTargetType()).append(",");
                writer.append(log.getTargetName() != null ? log.getTargetName() : "").append(",");
                writer.append(log.getOperationResult() == 1 ? "成功" : "失败").append(",");
                writer.append(log.getCreateTime() != null ?
                    new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(log.getCreateTime()) : "").append(",");
                writer.append(log.getClientIp() != null ? log.getClientIp() : "").append("\n");
            }
        }

        return filePath;
    }

    private String exportToExcel(List<PermissionOperationLog> logs, String fileName) {
        // TODO: 实现Excel导出功能，需要引入POI库
        // 这里简化实现，返回CSV格式
        try {
            return exportToCsv(logs, fileName + "_excel");
        } catch (IOException e) {
            log.error("导出Excel失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "导出Excel失败");
        }
    }
}
