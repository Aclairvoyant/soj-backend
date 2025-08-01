package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.PermissionRoleAction;
import com.sjdddd.sojbackend.model.vo.permission.PermissionActionVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 角色权限关联 Mapper
 */
@Mapper
public interface PermissionRoleActionMapper extends BaseMapper<PermissionRoleAction> {
    
    /**
     * 根据角色ID获取权限操作ID列表
     */
    List<Long> selectActionIdsByRoleId(@Param("roleId") Long roleId);
    
    /**
     * 根据角色代码获取权限操作ID列表
     */
    List<Long> selectActionIdsByRoleCode(@Param("roleCode") String roleCode);
    
    /**
     * 根据操作ID获取拥有该权限的角色ID列表
     */
    List<Long> selectRoleIdsByActionId(@Param("actionId") Long actionId);
    
    /**
     * 批量删除角色权限关联
     */
    int deleteBatchByRoleId(@Param("roleId") Long roleId);
    
    /**
     * 批量插入角色权限关联
     */
    int insertBatch(@Param("roleActions") List<PermissionRoleAction> roleActions);
    
    /**
     * 检查角色是否有指定权限
     */
    int checkRoleHasAction(@Param("roleId") Long roleId, @Param("actionId") Long actionId);
    
    /**
     * 根据角色代码检查是否有指定权限
     */
    int checkRoleCodeHasActionCode(@Param("roleCode") String roleCode, @Param("actionCode") String actionCode);
    
    /**
     * 根据角色ID获取详细的权限操作信息
     */
    List<PermissionActionVO> selectActionDetailsByRoleId(@Param("roleId") Long roleId);
}