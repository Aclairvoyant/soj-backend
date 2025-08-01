package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.sjdddd.sojbackend.model.entity.PermissionOperationLog;
import com.sjdddd.sojbackend.model.dto.permission.PermissionOperationLogQueryRequest;
import com.sjdddd.sojbackend.model.vo.permission.PermissionOperationLogVO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 权限操作日志服务接口
 * 
 * 负责权限操作的审计日志记录、查询和管理
 * 
 * @author sjdddd
 */
public interface PermissionLogService extends IService<PermissionOperationLog> {

    /**
     * 记录权限操作日志
     * 
     * @param operatorId 操作人ID
     * @param operatorName 操作人姓名
     * @param operationType 操作类型
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @param targetName 目标名称
     * @param operationDetails 操作详情
     * @param operationResult 操作结果
     * @param errorMessage 错误信息
     * @param clientIp 客户端IP
     * @param userAgent 用户代理
     * @return 日志记录ID
     */
    Long recordOperationLog(Long operatorId, String operatorName, String operationType,
                           String targetType, Long targetId, String targetName,
                           Map<String, Object> operationDetails, Boolean operationResult,
                           String errorMessage, String clientIp, String userAgent);

    /**
     * 异步记录权限操作日志
     * 
     * @param operatorId 操作人ID
     * @param operatorName 操作人姓名
     * @param operationType 操作类型
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @param targetName 目标名称
     * @param operationDetails 操作详情
     * @param operationResult 操作结果
     * @param errorMessage 错误信息
     * @param clientIp 客户端IP
     * @param userAgent 用户代理
     */
    void recordOperationLogAsync(Long operatorId, String operatorName, String operationType,
                                String targetType, Long targetId, String targetName,
                                Map<String, Object> operationDetails, Boolean operationResult,
                                String errorMessage, String clientIp, String userAgent);

    /**
     * 记录用户角色变更日志
     * 
     * @param operatorId 操作人ID
     * @param targetUserId 目标用户ID
     * @param oldRoleCode 原角色代码
     * @param newRoleCode 新角色代码
     * @param reason 变更原因
     * @param clientIp 客户端IP
     * @return 日志记录ID
     */
    Long recordRoleChangeLog(Long operatorId, Long targetUserId, String oldRoleCode, 
                            String newRoleCode, String reason, String clientIp);

    /**
     * 记录权限配置变更日志
     * 
     * @param operatorId 操作人ID
     * @param roleId 角色ID
     * @param operationType 操作类型（ADD_PERMISSION/REMOVE_PERMISSION/CONFIGURE_PERMISSION）
     * @param permissionChanges 权限变更详情
     * @param clientIp 客户端IP
     * @return 日志记录ID
     */
    Long recordPermissionConfigLog(Long operatorId, Long roleId, String operationType,
                                  Map<String, Object> permissionChanges, String clientIp);

    /**
     * 记录资源权限操作日志
     * 
     * @param operatorId 操作人ID
     * @param targetUserId 目标用户ID
     * @param resourceType 资源类型
     * @param resourceId 资源ID
     * @param actionCode 操作代码
     * @param operationType 操作类型（GRANT/REVOKE）
     * @param clientIp 客户端IP
     * @return 日志记录ID
     */
    Long recordResourcePermissionLog(Long operatorId, Long targetUserId, String resourceType,
                                    Long resourceId, String actionCode, String operationType,
                                    String clientIp);

    /**
     * 分页查询操作日志
     * 
     * @param queryRequest 查询请求
     * @return 分页日志视图对象
     */
    IPage<PermissionOperationLogVO> getOperationLogPage(PermissionOperationLogQueryRequest queryRequest);

    /**
     * 根据操作人查询日志
     * 
     * @param operatorId 操作人ID
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param current 当前页
     * @param size 页大小
     * @return 分页日志视图对象
     */
    IPage<PermissionOperationLogVO> getLogsByOperator(Long operatorId, LocalDateTime startTime,
                                                     LocalDateTime endTime, long current, long size);

    /**
     * 根据目标用户查询日志
     * 
     * @param targetUserId 目标用户ID
     * @param operationType 操作类型
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param current 当前页
     * @param size 页大小
     * @return 分页日志视图对象
     */
    IPage<PermissionOperationLogVO> getLogsByTarget(Long targetUserId, String operationType,
                                                   LocalDateTime startTime, LocalDateTime endTime,
                                                   long current, long size);

    /**
     * 获取操作日志统计信息
     * 
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 统计信息映射
     */
    Map<String, Object> getOperationStatistics(LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 导出操作日志
     * 
     * @param queryRequest 查询请求
     * @param format 导出格式（excel/csv）
     * @return 导出文件路径
     */
    String exportOperationLogs(PermissionOperationLogQueryRequest queryRequest, String format);

    /**
     * 清理过期日志
     * 
     * @param retentionDays 保留天数
     * @return 清理的日志数量
     */
    int cleanExpiredLogs(int retentionDays);

    /**
     * 获取敏感操作日志
     * 
     * @param days 最近天数
     * @return 敏感操作日志列表
     */
    List<PermissionOperationLogVO> getSensitiveOperationLogs(int days);

    /**
     * 检查操作日志完整性
     * 
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 完整性检查结果
     */
    Map<String, Object> checkLogIntegrity(LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 脱敏处理操作详情
     * 
     * @param operationDetails 原始操作详情
     * @return 脱敏后的操作详情
     */
    Map<String, Object> desensitizeOperationDetails(Map<String, Object> operationDetails);

    /**
     * 获取用户的权限操作历史
     * 
     * @param userId 用户ID
     * @param days 最近天数
     * @return 操作历史列表
     */
    List<PermissionOperationLogVO> getUserPermissionHistory(Long userId, int days);

    /**
     * 批量记录操作日志
     * 
     * @param logs 日志列表
     * @return 成功记录的日志数量
     */
    int batchRecordLogs(List<PermissionOperationLog> logs);
}