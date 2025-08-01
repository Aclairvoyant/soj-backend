package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.sjdddd.sojbackend.model.entity.PermissionRole;
import com.sjdddd.sojbackend.model.dto.permission.RolePermissionDTO;
import com.sjdddd.sojbackend.model.vo.permission.RoleManagementVO;

import java.util.List;

/**
 * 角色服务接口
 * 
 * 负责角色管理、角色权限配置等功能
 * 
 * @author sjdddd
 */
public interface RoleService extends IService<PermissionRole> {

    /**
     * 获取所有角色列表
     * 
     * @return 角色管理视图对象列表
     */
    List<RoleManagementVO> getAllRoles();

    /**
     * 根据角色代码获取角色信息
     * 
     * @param roleCode 角色代码
     * @return 角色实体
     */
    PermissionRole getRoleByCode(String roleCode);

    /**
     * 创建新角色
     * 
     * @param roleName 角色名称
     * @param roleCode 角色代码
     * @param roleLevel 角色级别
     * @param description 角色描述
     * @param operatorId 操作人ID
     * @return 创建的角色ID
     */
    Long createRole(String roleName, String roleCode, Integer roleLevel, String description, Long operatorId);

    /**
     * 更新角色信息
     * 
     * @param roleId 角色ID
     * @param roleName 角色名称
     * @param description 角色描述
     * @param operatorId 操作人ID
     * @return 是否更新成功
     */
    boolean updateRole(Long roleId, String roleName, String description, Long operatorId);

    /**
     * 删除角色
     * 
     * @param roleId 角色ID
     * @param operatorId 操作人ID
     * @return 是否删除成功
     */
    boolean deleteRole(Long roleId, Long operatorId);

    /**
     * 获取角色的权限配置
     * 
     * @param roleCode 角色代码
     * @return 角色权限传输对象
     */
    RolePermissionDTO getRolePermissions(String roleCode);

    /**
     * 配置角色权限
     * 
     * @param roleId 角色ID
     * @param actionIds 权限操作ID列表
     * @param operatorId 操作人ID
     * @return 是否配置成功
     */
    boolean configureRolePermissions(Long roleId, List<Long> actionIds, Long operatorId);

    /**
     * 添加角色权限
     * 
     * @param roleId 角色ID
     * @param actionIds 要添加的权限操作ID列表
     * @param operatorId 操作人ID
     * @return 是否添加成功
     */
    boolean addRolePermissions(Long roleId, List<Long> actionIds, Long operatorId);

    /**
     * 移除角色权限
     * 
     * @param roleId 角色ID
     * @param actionIds 要移除的权限操作ID列表
     * @param operatorId 操作人ID
     * @return 是否移除成功
     */
    boolean removeRolePermissions(Long roleId, List<Long> actionIds, Long operatorId);

    /**
     * 检查角色是否具有指定权限
     * 
     * @param roleCode 角色代码
     * @param actionCode 权限操作代码
     * @return 是否具有权限
     */
    boolean roleHasPermission(String roleCode, String actionCode);

    /**
     * 获取角色的所有权限代码
     * 
     * @param roleCode 角色代码
     * @return 权限代码列表
     */
    List<String> getRolePermissionCodes(String roleCode);

    /**
     * 获取使用指定角色的用户数量
     * 
     * @param roleId 角色ID
     * @return 用户数量
     */
    Long getUserCountByRole(Long roleId);

    /**
     * 检查角色代码是否已存在
     * 
     * @param roleCode 角色代码
     * @param excludeRoleId 排除的角色ID（用于更新时检查）
     * @return 是否已存在
     */
    boolean isRoleCodeExists(String roleCode, Long excludeRoleId);

    /**
     * 检查角色级别是否合法
     * 
     * @param roleLevel 角色级别
     * @param operatorRoleLevel 操作人角色级别
     * @return 是否合法
     */
    boolean isValidRoleLevel(Integer roleLevel, Integer operatorRoleLevel);

    /**
     * 刷新角色权限缓存
     * 
     * @param roleCode 角色代码
     */
    void refreshRolePermissionCache(String roleCode);

    /**
     * 批量刷新角色权限缓存
     * 
     * @param roleCodes 角色代码列表
     */
    void batchRefreshRolePermissionCache(List<String> roleCodes);

    /**
     * 获取角色层级关系
     * 
     * @param roleCode 角色代码
     * @return 包含该角色及其上级角色的代码列表
     */
    List<String> getRoleHierarchy(String roleCode);

    /**
     * 获取指定角色的权限操作列表
     * 
     * @param roleId 角色ID
     * @return 角色拥有的权限操作列表
     */
    List<com.sjdddd.sojbackend.model.vo.permission.PermissionActionVO> getRoleActions(Long roleId);
}