package com.sjdddd.sojbackend.service;

import com.sjdddd.sojbackend.model.dto.permission.UserPermissionDTO;
import com.sjdddd.sojbackend.model.dto.permission.BatchPermissionUpdateDTO;
import com.sjdddd.sojbackend.model.vo.permission.UserPermissionVO;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 权限服务接口
 *
 * 负责用户权限检查、权限管理和权限缓存等核心功能
 *
 * @author sjdddd
 */
public interface PermissionService {

    /**
     * 检查用户是否具有指定权限
     *
     * @param userId 用户ID
     * @param actionCode 权限操作代码 (格式: module:action，如 "question_manage:create")
     * @return 是否具有权限
     */
    boolean hasPermission(Long userId, String actionCode);

    /**
     * 检查用户是否具有多个权限（AND逻辑）
     *
     * @param userId 用户ID
     * @param actionCodes 权限操作代码列表
     * @return 是否具有所有权限
     */
    boolean hasPermissions(Long userId, List<String> actionCodes);

    /**
     * 检查用户是否具有任一权限（OR逻辑）
     *
     * @param userId 用户ID
     * @param actionCodes 权限操作代码列表
     * @return 是否具有任一权限
     */
    boolean hasAnyPermission(Long userId, List<String> actionCodes);

    /**
     * 检查用户对特定资源是否具有权限
     *
     * @param userId 用户ID
     * @param resourceType 资源类型 (question, contest, post等)
     * @param resourceId 资源ID
     * @param actionCode 操作代码
     * @return 是否具有资源权限
     */
    boolean hasResourcePermission(Long userId, String resourceType, Long resourceId, String actionCode);

    /**
     * 获取用户完整权限信息
     *
     * @param userId 用户ID
     * @return 用户权限视图对象
     */
    UserPermissionVO getUserPermissions(Long userId);

    /**
     * 获取用户权限传输对象（用于内部服务调用）
     *
     * @param userId 用户ID
     * @return 用户权限传输对象
     */
    UserPermissionDTO getUserPermissionDTO(Long userId);

    /**
     * 修改用户角色
     *
     * @param userId 用户ID
     * @param roleCode 新角色代码
     * @param operatorId 操作人ID
     * @param reason 修改原因
     * @return 是否修改成功
     */
    boolean changeUserRole(Long userId, String roleCode, Long operatorId, String reason);

    /**
     * 批量修改用户权限
     *
     * @param batchUpdateDTO 批量更新数据传输对象
     * @param operatorId 操作人ID
     * @return 批量操作任务ID
     */
    String batchUpdateUserPermissions(BatchPermissionUpdateDTO batchUpdateDTO, Long operatorId);

    /**
     * 为用户授予特定资源权限
     *
     * @param userId 用户ID
     * @param resourceType 资源类型
     * @param resourceId 资源ID
     * @param actionCode 操作代码
     * @param expireTime 过期时间（可为null，表示永不过期）
     * @param operatorId 操作人ID
     * @return 是否授权成功
     */
    boolean grantResourcePermission(Long userId, String resourceType, Long resourceId,
                                    String actionCode, Date expireTime, Long operatorId);

    /**
     * 撤销用户特定资源权限
     *
     * @param userId 用户ID
     * @param resourceType 资源类型
     * @param resourceId 资源ID
     * @param actionCode 操作代码
     * @param operatorId 操作人ID
     * @return 是否撤销成功
     */
    boolean revokeResourcePermission(Long userId, String resourceType, Long resourceId,
                                    String actionCode, Long operatorId);

    /**
     * 刷新用户权限缓存
     *
     * @param userId 用户ID
     */
    void refreshUserPermissionCache(Long userId);

    /**
     * 批量刷新用户权限缓存
     *
     * @param userIds 用户ID列表
     */
    void batchRefreshUserPermissionCache(List<Long> userIds);

    /**
     * 获取用户所有资源权限
     *
     * @param userId 用户ID
     * @param resourceType 资源类型（为null则获取所有类型）
     * @return 资源权限列表
     */
    List<UserPermissionDTO.ResourcePermission> getUserResourcePermissions(Long userId, String resourceType);

    /**
     * 检查权限操作的合法性
     *
     * @param operatorId 操作人ID
     * @param targetUserId 目标用户ID
     * @param operation 操作类型
     * @return 是否有权限执行该操作
     */
    boolean canOperateOnUser(Long operatorId, Long targetUserId, String operation);

    /**
     * 权限缓存预热
     */
    void warmUpPermissionCache();

    /**
     * 获取权限缓存统计信息
     *
     * @return 缓存统计信息
     */
    Map<String, Object> getPermissionCacheStats();

    /**
     * 获取用户权限列表（分页）
     *
     * @param roleCode 角色代码筛选
     * @param userName 用户名模糊搜索
     * @param userAccount 用户账号模糊搜索
     * @param sortField 排序字段
     * @param sortOrder 排序方向
     * @param current 当前页
     * @param pageSize 页面大小
     * @return 分页用户权限列表
     */
    Map<String, Object> getUserPermissionList(String roleCode, String userName, String userAccount,
                                              String sortField, String sortOrder, Long current, Long pageSize);

    /**
     * 批量修改用户角色
     *
     * @param userIds 用户ID列表
     * @param targetRoleCode 目标角色代码
     * @param operatorId 操作人ID
     * @param reason 操作原因
     * @return 批量操作任务ID
     */
    String batchUpdateUserRoles(List<Long> userIds, String targetRoleCode, Long operatorId, String reason);

    /**
     * 获取权限模块列表
     *
     * @return 权限模块列表
     */
    List<com.sjdddd.sojbackend.model.vo.permission.PermissionModuleVO> getPermissionModules();

    /**
     * 获取权限操作列表
     *
     * @param moduleCode 模块代码（可选）
     * @return 权限操作列表
     */
    List<com.sjdddd.sojbackend.model.vo.permission.PermissionActionVO> getPermissionActions(String moduleCode);

    /**
     * 清理指定类型的权限缓存
     *
     * @param cacheType 缓存类型 (user|role|resource|all)
     * @return 清理结果
     */
    boolean clearPermissionCache(String cacheType);

    /**
     * 获取单个缓存详情
     *
     * @param cacheKey 缓存键
     * @return 缓存详情
     */
    Map<String, Object> getCacheDetail(String cacheKey);

    /**
     * 清理单个缓存
     *
     * @param cacheKey 缓存键
     * @return 是否清理成功
     */
    boolean clearSingleCache(String cacheKey);
}
