package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.manager.PermissionCacheManager;
import com.sjdddd.sojbackend.mapper.*;
import com.sjdddd.sojbackend.model.vo.permission.BatchRoleResult;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.sjdddd.sojbackend.model.dto.permission.UserPermissionDTO;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.model.vo.permission.PermissionActionVO;
import com.sjdddd.sojbackend.model.vo.permission.PermissionModuleVO;
import com.sjdddd.sojbackend.model.vo.permission.UserPermissionVO;
import com.sjdddd.sojbackend.service.PermissionLogService;
import com.sjdddd.sojbackend.service.PermissionService;
import com.sjdddd.sojbackend.utils.RedisKeyScanner;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 权限服务实现类
 *
 * @author sjdddd
 */
@Service
@Slf4j
public class PermissionServiceImpl implements PermissionService {

    @Resource
    private UserMapper userMapper;

    @Resource
    private TransactionTemplate transactionTemplate;

    @Resource
    private PermissionRoleMapper permissionRoleMapper;

    @Resource
    private PermissionActionMapper permissionActionMapper;

    @Resource
    private PermissionModuleMapper permissionModuleMapper;

    @Resource
    private PermissionRoleActionMapper permissionRoleActionMapper;

    @Resource
    private PermissionUserResourceMapper permissionUserResourceMapper;

    @Resource
    private PermissionLogService permissionLogService;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private RedisKeyScanner redisKeyScanner;

    @Resource
    private PermissionCacheManager permissionCacheManager;


    @Override
    public boolean hasPermission(Long userId, String actionCode) {
        if (userId == null || StringUtils.isBlank(actionCode)) {
            return false;
        }

        try {
            // 先从缓存获取用户权限
            UserPermissionDTO userPermission = permissionCacheManager.getUserPermissionFromCache(userId);
            if (userPermission == null) {
                userPermission = permissionCacheManager.loadUserPermissionFromDB(userId);
                if (userPermission != null) {
                    permissionCacheManager.cacheUserPermission(userId, userPermission);
                }
            }

            if (userPermission == null) {
                return false;
            }

            // 检查角色级别权限
            return checkRolePermission(userPermission.getRoleCode(), actionCode);

        } catch (Exception e) {
            log.error("检查用户权限失败, userId: {}, actionCode: {}", userId, actionCode, e);
            return false;
        }
    }

    @Override
    public boolean hasPermissions(Long userId, List<String> actionCodes) {
        if (userId == null || actionCodes == null || actionCodes.isEmpty()) {
            return false;
        }

        return actionCodes.stream().allMatch(actionCode -> hasPermission(userId, actionCode));
    }

    @Override
    public boolean hasAnyPermission(Long userId, List<String> actionCodes) {
        if (userId == null || actionCodes == null || actionCodes.isEmpty()) {
            return false;
        }

        return actionCodes.stream().anyMatch(actionCode -> hasPermission(userId, actionCode));
    }

    @Override
    public boolean hasResourcePermission(Long userId, String resourceType, Long resourceId, String actionCode) {
        if (userId == null || StringUtils.isAnyBlank(resourceType, actionCode) || resourceId == null) {
            return false;
        }

        try {
            // 解析权限代码：如果是 "module:action" 格式，提取 action 部分
            String actualActionCode = actionCode;
            if (actionCode.contains(":")) {
                String[] parts = actionCode.split(":");
                if (parts.length == 2) {
                    actualActionCode = parts[1]; // 提取 action 部分
                    log.debug("解析资源权限代码: {} -> {}", actionCode, actualActionCode);
                }
            }

            // 先检查基础权限
            if (!hasPermission(userId, actionCode)) {
                return false;
            }

            // 检查资源级权限，使用缓存管理器
            Boolean cached = permissionCacheManager.getResourcePermissionFromCache(resourceType, resourceId, userId, actualActionCode);
            if (cached != null) {
                return cached;
            }

            // 查询数据库
            int hasPermissionCount = permissionUserResourceMapper.checkUserResourcePermission(userId, resourceType, resourceId, actualActionCode);
            boolean hasResourcePermission = hasPermissionCount > 0;

            // 缓存结果
            permissionCacheManager.cacheResourcePermission(resourceType, resourceId, userId, actualActionCode, hasResourcePermission);

            return hasResourcePermission;

        } catch (Exception e) {
            log.error("检查资源权限失败, userId: {}, resourceType: {}, resourceId: {}, actionCode: {}",
                     userId, resourceType, resourceId, actionCode, e);
            return false;
        }
    }

    @Override
    public UserPermissionVO getUserPermissions(Long userId) {
        UserPermissionDTO dto = getUserPermissionDTO(userId);
        if (dto == null) {
            return null;
        }

        UserPermissionVO vo = new UserPermissionVO();
        BeanUtils.copyProperties(dto, vo);

        // 转换权限数据结构
        if (dto.getPermissions() != null) {
            List<UserPermissionVO.ModulePermissionVO> modulePermissions = dto.getPermissions().stream()
                .map(this::convertToModulePermissionVO)
                .collect(Collectors.toList());
            vo.setPermissions(modulePermissions);
        }

        return vo;
    }

    @Override
    public UserPermissionDTO getUserPermissionDTO(Long userId) {
        // 直接使用缓存管理器中的实现
        return permissionCacheManager.loadUserPermissionFromDB(userId);
    }

    @Override
    @Transactional
    public boolean changeUserRole(Long userId, String roleCode, Long operatorId, String reason) {
        if (userId == null || StringUtils.isBlank(roleCode) || operatorId == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }

        try {
            // Lock both identities in a consistent order so a concurrent role change
            // cannot invalidate either the operator's authority or the target hierarchy.
            List<User> users = userMapper.selectList(new QueryWrapper<User>()
                    .in("id", List.of(operatorId, userId)).orderByAsc("id").last("FOR UPDATE"));
            User operator = users.stream().filter(u -> operatorId.equals(u.getId())).findFirst().orElse(null);
            User user = users.stream().filter(u -> userId.equals(u.getId())).findFirst().orElse(null);
            ThrowUtils.throwIf(operator == null || user == null, ErrorCode.NOT_FOUND_ERROR, "用户不存在");
            PermissionRole actor = permissionRoleMapper.selectByRoleCode(operator.getUserRole());
            PermissionRole target = permissionRoleMapper.selectByRoleCode(user.getUserRole());
            PermissionRole newRole = permissionRoleMapper.selectByRoleCode(roleCode);
            ThrowUtils.throwIf(newRole == null || !Integer.valueOf(1).equals(newRole.getStatus()),
                    ErrorCode.PARAMS_ERROR, "目标角色不存在或已禁用");
            ThrowUtils.throwIf(actor == null || !Integer.valueOf(1).equals(actor.getStatus()) || target == null,
                    ErrorCode.NO_AUTH_ERROR, "角色不可用");
            if (!"super_admin".equals(actor.getRoleCode())) {
                ThrowUtils.throwIf("ban".equals(actor.getRoleCode()) || actor.getRoleLevel() <= target.getRoleLevel()
                                || actor.getRoleLevel() <= newRole.getRoleLevel() || "super_admin".equals(newRole.getRoleCode())
                                || !checkRolePermission(actor.getRoleCode(), "user_manage:edit"),
                        ErrorCode.NO_AUTH_ERROR, "无权变更该用户或授予该角色");
            }
            String oldRoleCode = user.getUserRole();
            User updateUser = new User();
            updateUser.setId(userId);
            updateUser.setUserRole(newRole.getRoleCode());
            updateUser.setRoleId(newRole.getId());
            updateUser.setPermissionVersion(Objects.requireNonNullElse(user.getPermissionVersion(), 0) + 1);
            updateUser.setUpdateTime(new Date());
            int result = userMapper.updateById(updateUser);
            if (result > 0) {
                // 清除权限缓存
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override public void afterCommit() { permissionCacheManager.clearAllUserRelatedCache(userId); }
                });

                // 记录操作日志
                permissionLogService.recordRoleChangeLog(operatorId, userId, oldRoleCode, roleCode, reason, null);

                return true;
            }

            return false;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("修改用户角色失败, userId: {}, roleCode: {}", userId, roleCode, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "修改用户角色失败");
        }
    }

    @Override
    @Transactional
    public boolean grantResourcePermission(Long userId, String resourceType, Long resourceId,
                                         String actionCode, Date expireTime, Long operatorId) {
        if (userId == null || StringUtils.isAnyBlank(resourceType, actionCode) || resourceId == null || operatorId == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }

        try {
            // 检查操作权限
            ThrowUtils.throwIf(!canOperateOnUser(operatorId, userId, "GRANT_RESOURCE_PERMISSION"),
                              ErrorCode.NO_AUTH_ERROR, "无权限执行此操作");

            // 检查是否已存在权限记录
            QueryWrapper<PermissionUserResource> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("userId", userId)
                       .eq("resourceType", resourceType)
                       .eq("resourceId", resourceId)
                       .eq("actionCode", actionCode)
                       .eq("isDelete", 0);

            PermissionUserResource existing = permissionUserResourceMapper.selectOne(queryWrapper);

            if (existing != null) {
                // 更新现有记录
                existing.setGranted(1);
                existing.setExpireTime(expireTime);
                existing.setUpdateTime(new Date());
                int result = permissionUserResourceMapper.updateById(existing);

                if (result > 0) {
                    // 清除缓存
                    clearResourcePermissionCache(resourceType, resourceId, userId);
                    // 记录日志
                    permissionLogService.recordResourcePermissionLog(operatorId, userId, resourceType, resourceId, actionCode, "GRANT", null);
                    return true;
                }
            } else {
                // 创建新记录
                PermissionUserResource newPermission = new PermissionUserResource();
                newPermission.setUserId(userId);
                newPermission.setResourceType(resourceType);
                newPermission.setResourceId(resourceId);
                newPermission.setActionCode(actionCode);
                newPermission.setGranted(1);
                newPermission.setExpireTime(expireTime);
                newPermission.setCreateTime(new Date());
                newPermission.setUpdateTime(new Date());

                int result = permissionUserResourceMapper.insert(newPermission);

                if (result > 0) {
                    // 清除缓存
                    clearResourcePermissionCache(resourceType, resourceId, userId);
                    // 记录日志
                    permissionLogService.recordResourcePermissionLog(operatorId, userId, resourceType, resourceId, actionCode, "GRANT", null);
                    return true;
                }
            }

            return false;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("授权资源权限失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "授权资源权限失败");
        }
    }

    @Override
    @Transactional
    public boolean revokeResourcePermission(Long userId, String resourceType, Long resourceId,
                                          String actionCode, Long operatorId) {
        if (userId == null || StringUtils.isAnyBlank(resourceType, actionCode) || resourceId == null || operatorId == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }

        try {
            // 检查操作权限
            ThrowUtils.throwIf(!canOperateOnUser(operatorId, userId, "REVOKE_RESOURCE_PERMISSION"),
                              ErrorCode.NO_AUTH_ERROR, "无权限执行此操作");

            // 更新权限记录
            QueryWrapper<PermissionUserResource> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("userId", userId)
                       .eq("resourceType", resourceType)
                       .eq("resourceId", resourceId)
                       .eq("actionCode", actionCode)
                       .eq("isDelete", 0);

            PermissionUserResource existing = permissionUserResourceMapper.selectOne(queryWrapper);

            if (existing != null) {
                existing.setGranted(0);
                existing.setUpdateTime(new Date());
                int result = permissionUserResourceMapper.updateById(existing);

                if (result > 0) {
                    // 清除缓存
                    clearResourcePermissionCache(resourceType, resourceId, userId);
                    // 记录日志
                    permissionLogService.recordResourcePermissionLog(operatorId, userId, resourceType, resourceId, actionCode, "REVOKE", null);
                    return true;
                }
            }

            return false;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("撤销资源权限失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "撤销资源权限失败");
        }
    }

    @Override
    public void refreshUserPermissionCache(Long userId) {
        if (userId != null) {
            permissionCacheManager.clearAllUserRelatedCache(userId);
        }
    }

    @Override
    public void batchRefreshUserPermissionCache(List<Long> userIds) {
        if (userIds != null && !userIds.isEmpty()) {
            userIds.forEach(permissionCacheManager::clearAllUserRelatedCache);
        }
    }

    @Override
    public List<UserPermissionDTO.ResourcePermission> getUserResourcePermissions(Long userId, String resourceType) {
        if (userId == null) {
            return Collections.emptyList();
        }

        try {
            QueryWrapper<PermissionUserResource> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("userId", userId)
                       .eq("granted", 1)
                       .eq("isDelete", 0);

            if (StringUtils.isNotBlank(resourceType)) {
                queryWrapper.eq("resourceType", resourceType);
            }

            List<PermissionUserResource> resourcePermissions = permissionUserResourceMapper.selectList(queryWrapper);

            return resourcePermissions.stream()
                .filter(rp -> rp.getExpireTime() == null || rp.getExpireTime().after(new Date()))
                .map(this::convertToResourcePermission)
                .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("获取用户资源权限失败, userId: {}", userId, e);
            return Collections.emptyList();
        }
    }

    @Override
    public boolean canOperateOnUser(Long operatorId, Long targetUserId, String operation) {
        if (operatorId == null || targetUserId == null || StringUtils.isBlank(operation)) {
            return false;
        }

        try {
            // 获取操作人权限
            UserPermissionDTO operatorPermission = getUserPermissionDTO(operatorId);
            UserPermissionDTO targetPermission = getUserPermissionDTO(targetUserId);

            if (operatorPermission == null || targetPermission == null) {
                return false;
            }

            // 超级管理员可以操作所有用户
            if ("super_admin".equals(operatorPermission.getRoleCode())) {
                return true;
            }

            // 不能操作同级或更高级用户
            if (operatorPermission.getRoleLevel() <= targetPermission.getRoleLevel()) {
                return false;
            }

            // 根据操作类型检查具体权限
            switch (operation) {
                case "CHANGE_ROLE":
                    return hasPermission(operatorId, "user_manage:edit");
                case "GRANT_RESOURCE_PERMISSION":
                case "REVOKE_RESOURCE_PERMISSION":
                    return hasPermission(operatorId, "user_manage:audit");
                default:
                    return false;
            }

        } catch (Exception e) {
            log.error("检查操作权限失败", e);
            return false;
        }
    }

    // 私有辅助方法


    private boolean checkRolePermission(String roleCode, String actionCode) {
        if (StringUtils.isAnyBlank(roleCode, actionCode)) {
            return false;
        }

        // 从缓存获取角色权限（完整 "module:action" 格式）
        Set<String> rolePermissions = permissionCacheManager.getRolePermissionFromCache(roleCode);

        if (rolePermissions == null) {
            // 从数据库加载角色权限
            rolePermissions = permissionCacheManager.loadRolePermissionsFromDB(roleCode);
            if (rolePermissions != null) {
                permissionCacheManager.cacheRolePermission(roleCode, rolePermissions);
            }
        }

        if (rolePermissions == null || rolePermissions.isEmpty()) {
            log.debug("权限检查结果: roleCode={}, actionCode={}, hasPermission=false (无角色权限)", roleCode, actionCode);
            return false;
        }

        // 严禁剥离模块前缀：必须匹配完整的 "module:action"，或显式通配符 "*:*" / "module:*"
        boolean hasPermission = rolePermissions.contains(actionCode) || rolePermissions.contains("*:*");
        if (!hasPermission && actionCode.contains(":")) {
            String modulePrefix = actionCode.substring(0, actionCode.indexOf(':'));
            hasPermission = rolePermissions.contains(modulePrefix + ":*");
        }

        log.debug("权限检查结果: roleCode={}, actionCode={}, hasPermission={}",
                 roleCode, actionCode, hasPermission);

        return hasPermission;
    }


    private UserPermissionVO.ModulePermissionVO convertToModulePermissionVO(UserPermissionDTO.ModulePermissionDTO dto) {
        UserPermissionVO.ModulePermissionVO vo = new UserPermissionVO.ModulePermissionVO();
        vo.setModuleCode(dto.getModuleCode());
        vo.setModuleName(dto.getModuleName());

        if (dto.getActions() != null) {
            List<UserPermissionVO.ActionPermissionVO> actions = dto.getActions().stream()
                .map(actionCode -> {
                    UserPermissionVO.ActionPermissionVO actionVO = new UserPermissionVO.ActionPermissionVO();
                    actionVO.setActionCode(actionCode);
                    actionVO.setActionName(getActionName(actionCode)); // 需要实现获取操作名称的方法
                    actionVO.setHasPermission(true);
                    return actionVO;
                })
                .collect(Collectors.toList());
            vo.setActions(actions);
        }

        return vo;
    }

    private String getActionName(String actionCode) {
        try {
            // 从缓存或数据库获取操作名称
            PermissionAction action = permissionActionMapper.selectByActionCode(actionCode);
            if (action != null && action.getIsDelete() == 0) {
                return action.getActionName();
            }

            // 如果找不到具体的操作名称，返回友好的显示名称
            return convertActionCodeToDisplayName(actionCode);
        } catch (Exception e) {
            log.warn("获取操作名称失败, actionCode: {}", actionCode, e);
            return convertActionCodeToDisplayName(actionCode);
        }
    }

    /**
     * 将操作代码转换为友好的显示名称
     */
    private String convertActionCodeToDisplayName(String actionCode) {
        if (StringUtils.isBlank(actionCode)) {
            return "未知操作";
        }

        // 根据常见的操作代码返回中文名称
        switch (actionCode.toLowerCase()) {
            case "view":
                return "查看";
            case "create":
                return "创建";
            case "edit":
                return "编辑";
            case "delete":
                return "删除";
            case "audit":
                return "审核";
            case "manage":
                return "管理";
            case "manage_permission":
                return "权限管理";
            case "send_notice":
                return "发送通知";
            case "view_log":
                return "查看日志";
            case "permission_admin":
                return "权限配置";
            default:
                // 如果是复合格式 (如 user_manage:create)，解析并返回友好名称
                if (actionCode.contains(":")) {
                    String[] parts = actionCode.split(":");
                    if (parts.length == 2) {
                        String moduleDisplay = convertModuleCodeToDisplayName(parts[0]);
                        String actionDisplay = convertActionCodeToDisplayName(parts[1]);
                        return moduleDisplay + "-" + actionDisplay;
                    }
                }
                return actionCode;
        }
    }

    /**
     * 将模块代码转换为友好的显示名称
     */
    private String convertModuleCodeToDisplayName(String moduleCode) {
        if (StringUtils.isBlank(moduleCode)) {
            return "未知模块";
        }

        switch (moduleCode.toLowerCase()) {
            case "user_manage":
                return "用户管理";
            case "question_manage":
                return "题目管理";
            case "contest_manage":
                return "竞赛管理";
            case "post_manage":
                return "帖子管理";
            case "system_manage":
                return "系统管理";
            default:
                return moduleCode;
        }
    }

    private UserPermissionDTO.ResourcePermission convertToResourcePermission(PermissionUserResource entity) {
        UserPermissionDTO.ResourcePermission dto = new UserPermissionDTO.ResourcePermission();
        dto.setResourceType(entity.getResourceType());
        dto.setResourceId(entity.getResourceId());
        dto.setActionCode(entity.getActionCode());
        dto.setGranted(entity.getGranted() == 1);
        dto.setExpireTime(entity.getExpireTime());
        return dto;
    }

    private void clearResourcePermissionCache(String resourceType, Long resourceId, Long userId) {
        // 使用缓存管理器清理缓存
        permissionCacheManager.clearResourcePermissionCache(resourceType, resourceId);
    }

    @Override
    public void warmUpPermissionCache() {
        try {
            log.info("开始权限缓存预热...");

            // 使用缓存管理器进行预热
            if (permissionCacheManager != null) {
                permissionCacheManager.warmUpCache();
            }

            log.info("权限缓存预热完成");
        } catch (Exception e) {
            log.error("权限缓存预热失败", e);
        }
    }

    @Override
    public Map<String, Object> getPermissionCacheStats() {
        try {
            // 使用缓存管理器获取统计信息
            if (permissionCacheManager != null) {
                return permissionCacheManager.getCacheStats();
            }
            return new HashMap<>();
        } catch (Exception e) {
            log.error("获取权限缓存统计失败", e);
            return new HashMap<>();
        }
    }

    @Override
    public Map<String, Object> getUserPermissionList(String roleCode, String userName, String userAccount,
                                                     String sortField, String sortOrder, Long current, Long pageSize) {

        // 构建查询条件
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();

        // 角色筛选
        if (StringUtils.isNotBlank(roleCode)) {
            queryWrapper.eq("userRole", roleCode);
        }

        // 用户名模糊搜索
        if (StringUtils.isNotBlank(userName)) {
            queryWrapper.like("userName", userName);
        }

        // 用户账号模糊搜索
        if (StringUtils.isNotBlank(userAccount)) {
            queryWrapper.like("userAccount", userAccount);
        }

        // 排序
        if (StringUtils.isNotBlank(sortField)) {
            boolean isAsc = "asc".equalsIgnoreCase(sortOrder);
            switch (sortField) {
                case "createTime":
                    queryWrapper.orderBy(true, isAsc, "createTime");
                    break;
                case "userName":
                    queryWrapper.orderBy(true, isAsc, "userName");
                    break;
                case "userRole":
                    queryWrapper.orderBy(true, isAsc, "userRole");
                    break;
                default:
                    queryWrapper.orderByDesc("createTime");
                    break;
            }
        } else {
            queryWrapper.orderByDesc("createTime");
        }

        // 计算分页参数
        long offset = (current - 1) * pageSize;
        queryWrapper.last("LIMIT " + offset + ", " + pageSize);

        // 查询用户列表
        List<User> users = userMapper.selectList(queryWrapper);

        // 查询总数
        QueryWrapper<User> countWrapper = new QueryWrapper<>();
        if (StringUtils.isNotBlank(roleCode)) {
            countWrapper.eq("userRole", roleCode);
        }
        if (StringUtils.isNotBlank(userName)) {
            countWrapper.like("userName", userName);
        }
        if (StringUtils.isNotBlank(userAccount)) {
            countWrapper.like("userAccount", userAccount);
        }
        long total = userMapper.selectCount(countWrapper);

        // 转换为VO对象
        List<UserPermissionVO> userPermissionVOs = users.stream().map(user -> {
            UserPermissionVO vo = new UserPermissionVO();
            BeanUtils.copyProperties(user, vo);

            // 手动设置字段名不匹配的字段
            vo.setUserId(user.getId());  // User.id -> UserPermissionVO.userId
            vo.setRoleCode(user.getUserRole());  // User.userRole -> UserPermissionVO.roleCode

            // 获取角色信息
            PermissionRole role = permissionRoleMapper.selectOne(
                new QueryWrapper<PermissionRole>().eq("roleCode", user.getUserRole())
            );
            if (role != null) {
                vo.setRoleName(role.getRoleName());
                vo.setRoleDescription(role.getDescription());
                vo.setRoleLevel(role.getRoleLevel());  // 设置角色级别
            }

            // 设置权限相关信息
            vo.setPermissionVersion(user.getPermissionVersion());

            return vo;
        }).collect(Collectors.toList());

        // 构建返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("list", userPermissionVOs);
        result.put("total", total);
        result.put("current", current);
        result.put("pageSize", pageSize);
        result.put("pages", (total + pageSize - 1) / pageSize);

        return result;
    }

    @Override
    public BatchRoleResult batchUpdateUserRoles(List<Long> userIds, String targetRoleCode, Long operatorId, String reason) {
        // 参数验证
        ThrowUtils.throwIf(userIds == null || userIds.isEmpty(), ErrorCode.PARAMS_ERROR, "用户ID列表不能为空");
        ThrowUtils.throwIf(StringUtils.isBlank(targetRoleCode), ErrorCode.PARAMS_ERROR, "目标角色代码不能为空");
        ThrowUtils.throwIf(operatorId == null, ErrorCode.PARAMS_ERROR, "操作人ID不能为空");

        List<String> succeeded = new ArrayList<>();
        List<BatchRoleResult.Failure> failed = new ArrayList<>();
        for (Long id : new LinkedHashSet<>(userIds)) {
            try {
                boolean changed = Boolean.TRUE.equals(transactionTemplate.execute(tx ->
                        changeUserRole(id, targetRoleCode, operatorId, reason)));
                if (changed) succeeded.add(String.valueOf(id));
                else failed.add(new BatchRoleResult.Failure(String.valueOf(id), "角色未更新"));
            } catch (BusinessException e) {
                failed.add(new BatchRoleResult.Failure(String.valueOf(id), e.getMessage()));
            } catch (RuntimeException e) {
                log.error("批量角色更新失败，用户 ID: {}", id, e);
                failed.add(new BatchRoleResult.Failure(String.valueOf(id), "更新失败"));
            }
        }
        return new BatchRoleResult(succeeded, failed);
    }

    @Override
    public List<PermissionModuleVO> getPermissionModules() {
        try {
            // 从数据库获取所有启用的权限模块
            QueryWrapper<PermissionModule> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("isDelete", 0)
                    .orderByAsc("sortOrder", "id");

            List<PermissionModule> modules = permissionModuleMapper.selectList(queryWrapper);

            // 转换为VO对象
            List<PermissionModuleVO> result = modules.stream()
                    .map(this::convertToPermissionModuleVO)
                    .collect(Collectors.toList());

            log.info("获取权限模块列表成功，共{}个模块", result.size());
            return result;

        } catch (Exception e) {
            log.error("获取权限模块列表失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "获取权限模块列表失败");
        }
    }

    @Override
    public List<PermissionActionVO> getPermissionActions(String moduleCode) {
        try {
            QueryWrapper<PermissionAction> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("isDelete", 0);

            // 如果指定了模块代码，则按模块过滤
            if (StringUtils.isNotBlank(moduleCode)) {
                // 先查找模块ID
                QueryWrapper<PermissionModule> moduleWrapper = new QueryWrapper<>();
                moduleWrapper.eq("moduleCode", moduleCode)
                        .eq("isDelete", 0);
                PermissionModule module = permissionModuleMapper.selectOne(moduleWrapper);

                if (module != null) {
                    queryWrapper.eq("moduleId", module.getId());
                } else {
                    log.warn("未找到模块代码为{}的模块", moduleCode);
                    return new ArrayList<>();
                }
            }

            queryWrapper.orderByAsc("id");
            List<PermissionAction> actions = permissionActionMapper.selectList(queryWrapper);

            // 转换为VO对象并填充模块信息
            List<PermissionActionVO> result = actions.stream()
                    .map(this::convertToPermissionActionVO)
                    .collect(Collectors.toList());

            log.info("获取权限操作列表成功，模块：{}，共{}个操作",
                    StringUtils.isBlank(moduleCode) ? "全部" : moduleCode, result.size());
            return result;

        } catch (Exception e) {
            log.error("获取权限操作列表失败，moduleCode: {}", moduleCode, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "获取权限操作列表失败");
        }
    }

    /**
     * 转换PermissionModule为PermissionModuleVO
     */
    private PermissionModuleVO convertToPermissionModuleVO(PermissionModule module) {
        if (module == null) {
            return null;
        }

        PermissionModuleVO vo = new PermissionModuleVO();
        vo.setId(module.getId());
        vo.setModuleCode(module.getModuleCode());
        vo.setModuleName(module.getModuleName());
        vo.setDescription(module.getDescription());

        // 处理可能为null的字段
        vo.setParentId(module.getParentId());
        vo.setModuleLevel(module.getModuleLevel());
        vo.setSortOrder(module.getSortOrder());
        vo.setStatus(module.getStatus());
        vo.setCreateTime(module.getCreateTime());
        vo.setUpdateTime(module.getUpdateTime());

        return vo;
    }

    /**
     * 转换PermissionAction为PermissionActionVO
     */
    private PermissionActionVO convertToPermissionActionVO(PermissionAction action) {
        if (action == null) {
            return null;
        }

        PermissionActionVO vo = new PermissionActionVO();
        vo.setId(action.getId());
        vo.setActionCode(action.getActionCode());
        vo.setActionName(action.getActionName());
        vo.setDescription(action.getDescription());
        vo.setCreateTime(action.getCreateTime());
        vo.setUpdateTime(action.getUpdateTime());

        // 填充模块信息
        if (action.getModuleId() != null) {
            try {
                PermissionModule module = permissionModuleMapper.selectById(action.getModuleId());
                if (module != null) {
                    vo.setModuleId(module.getId());
                    vo.setModuleCode(module.getModuleCode());
                    vo.setModuleName(module.getModuleName());
                }
            } catch (Exception e) {
                log.warn("获取操作{}的模块信息失败", action.getActionCode(), e);
            }
        }

        return vo;
    }

    @Override
    public boolean clearPermissionCache(String cacheType) {
        if (StringUtils.isBlank(cacheType)) {
            return false;
        }

        try {
            switch (cacheType.toLowerCase()) {
                case "user":
                    // 清理所有用户权限缓存
                    clearCacheByPattern("permission:user:*");
                    log.info("已清理所有用户权限缓存");
                    break;
                case "role":
                    // 清理所有角色权限缓存
                    clearCacheByPattern("permission:role:*");
                    log.info("已清理所有角色权限缓存");
                    break;
                case "resource":
                    // 清理所有资源权限缓存
                    clearCacheByPattern("permission:resource:*");
                    log.info("已清理所有资源权限缓存");
                    break;
                case "all":
                    // 清理所有权限相关缓存
                    clearCacheByPattern("permission:*");
                    log.info("已清理所有权限缓存");
                    break;
                default:
                    log.warn("不支持的缓存类型: {}", cacheType);
                    return false;
            }
            return true;
        } catch (Exception e) {
            log.error("清理权限缓存失败, cacheType: {}", cacheType, e);
            return false;
        }
    }

    @Override
    public Map<String, Object> getCacheDetail(String cacheKey) {
        Map<String, Object> detail = new HashMap<>();
        
        if (StringUtils.isBlank(cacheKey)) {
            return detail;
        }

        try {
            // 检查缓存是否存在
            Boolean exists = redisTemplate.hasKey(cacheKey);
            detail.put("exists", exists != null && exists);

            if (exists != null && exists) {
                // 获取缓存值
                Object value = redisTemplate.opsForValue().get(cacheKey);
                detail.put("value", value);

                // 获取过期时间
                Long expire = redisTemplate.getExpire(cacheKey, TimeUnit.SECONDS);
                detail.put("expireTime", expire);

                // 获取值的类型和大小
                detail.put("type", value != null ? value.getClass().getSimpleName() : "null");
                if (value instanceof String) {
                    detail.put("size", ((String) value).length());
                }

                // 根据缓存键分析缓存类型
                if (cacheKey.startsWith("permission:user:")) {
                    detail.put("cacheType", "用户权限缓存");
                } else if (cacheKey.startsWith("permission:role:")) {
                    detail.put("cacheType", "角色权限缓存");
                } else if (cacheKey.startsWith("permission:resource:")) {
                    detail.put("cacheType", "资源权限缓存");
                } else if (cacheKey.startsWith("permission:stats:")) {
                    detail.put("cacheType", "缓存统计信息");
                } else {
                    detail.put("cacheType", "其他缓存");
                }
            }
            
            detail.put("cacheKey", cacheKey);
            log.debug("获取缓存详情成功, cacheKey: {}", cacheKey);
            
        } catch (Exception e) {
            log.error("获取缓存详情失败, cacheKey: {}", cacheKey, e);
            detail.put("error", "获取缓存详情失败: " + e.getMessage());
        }

        return detail;
    }

    @Override
    public boolean clearSingleCache(String cacheKey) {
        if (StringUtils.isBlank(cacheKey)) {
            return false;
        }

        try {
            Boolean exists = redisTemplate.hasKey(cacheKey);
            if (exists != null && exists) {
                redisTemplate.delete(cacheKey);
                log.info("清理单个缓存成功, cacheKey: {}", cacheKey);
                return true;
            } else {
                log.warn("缓存不存在, cacheKey: {}", cacheKey);
                return false;
            }
        } catch (Exception e) {
            log.error("清理单个缓存失败, cacheKey: {}", cacheKey, e);
            return false;
        }
    }

    /**
     * 根据模式清理缓存
     */
    private void clearCacheByPattern(String pattern) {
        try {
            Set<String> keys = redisKeyScanner.scanKeys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.info("按模式清理缓存完成, pattern: {}, 清理数量: {}", pattern, keys.size());
            } else {
                log.info("按模式清理缓存，未找到匹配的缓存, pattern: {}", pattern);
            }
        } catch (Exception e) {
            log.error("按模式清理缓存失败, pattern: {}", pattern, e);
            throw e;
        }
    }
}
