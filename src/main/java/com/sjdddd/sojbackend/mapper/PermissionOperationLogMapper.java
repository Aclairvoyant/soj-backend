package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.PermissionOperationLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

/**
 * 权限操作日志 Mapper
 */
@Mapper
public interface PermissionOperationLogMapper extends BaseMapper<PermissionOperationLog> {
    
    /**
     * 根据操作人ID查询日志
     */
    List<PermissionOperationLog> selectByOperatorId(@Param("operatorId") Long operatorId);
    
    /**
     * 根据操作类型查询日志
     */
    List<PermissionOperationLog> selectByOperationType(@Param("operationType") String operationType);
    
    /**
     * 根据目标类型查询日志
     */
    List<PermissionOperationLog> selectByTargetType(@Param("targetType") String targetType);
    
    /**
     * 根据操作结果查询日志
     */
    List<PermissionOperationLog> selectByOperationResult(@Param("operationResult") Integer operationResult);
    
    /**
     * 根据时间范围查询日志
     */
    List<PermissionOperationLog> selectByTimeRange(@Param("startTime") Date startTime, 
                                                   @Param("endTime") Date endTime);
    
    /**
     * 根据条件查询日志（用于复杂查询）
     */
    List<PermissionOperationLog> selectByConditions(@Param("operatorId") Long operatorId,
                                                    @Param("operatorName") String operatorName,
                                                    @Param("operationType") String operationType,
                                                    @Param("targetType") String targetType,
                                                    @Param("operationResult") Integer operationResult,
                                                    @Param("startTime") Date startTime,
                                                    @Param("endTime") Date endTime);
    
    /**
     * 统计操作日志数量
     */
    Long countByConditions(@Param("operatorId") Long operatorId,
                          @Param("operationType") String operationType,
                          @Param("targetType") String targetType,
                          @Param("operationResult") Integer operationResult,
                          @Param("startTime") Date startTime,
                          @Param("endTime") Date endTime);
    
    /**
     * 获取最近的操作日志
     */
    List<PermissionOperationLog> selectRecentLogs(@Param("limit") Integer limit);
}