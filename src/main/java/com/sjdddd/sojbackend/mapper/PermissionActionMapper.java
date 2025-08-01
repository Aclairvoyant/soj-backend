package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.PermissionAction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 权限操作 Mapper
 */
@Mapper
public interface PermissionActionMapper extends BaseMapper<PermissionAction> {
    
    /**
     * 根据操作代码获取操作信息
     */
    PermissionAction selectByActionCode(@Param("actionCode") String actionCode);
    
    /**
     * 根据模块ID获取操作列表
     */
    List<PermissionAction> selectByModuleId(@Param("moduleId") Long moduleId);
    
    /**
     * 根据模块代码获取操作列表
     */
    List<PermissionAction> selectByModuleCode(@Param("moduleCode") String moduleCode);
    
    /**
     * 根据操作代码列表获取操作信息
     */
    List<PermissionAction> selectByActionCodes(@Param("actionCodes") List<String> actionCodes);
    
    /**
     * 获取所有操作（包含模块信息）
     */
    List<PermissionAction> selectAllWithModule();
}