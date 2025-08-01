package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.PermissionRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 权限角色 Mapper
 */
@Mapper
public interface PermissionRoleMapper extends BaseMapper<PermissionRole> {
    
    /**
     * 根据角色代码获取角色信息
     */
    PermissionRole selectByRoleCode(@Param("roleCode") String roleCode);
    
    /**
     * 根据角色级别获取角色列表
     */
    List<PermissionRole> selectByRoleLevel(@Param("roleLevel") Integer roleLevel);
    
    /**
     * 获取所有启用的角色
     */
    List<PermissionRole> selectEnabledRoles();
    
    /**
     * 根据角色级别范围获取角色列表
     */
    List<PermissionRole> selectByRoleLevelRange(@Param("minLevel") Integer minLevel, @Param("maxLevel") Integer maxLevel);
    
    /**
     * 统计使用该角色的用户数量
     */
    Long countUserByRoleId(@Param("roleId") Long roleId);
    
    /**
     * 获取角色的权限数量
     */
    Long countPermissionByRoleId(@Param("roleId") Long roleId);
}