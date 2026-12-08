package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.mapper.*;
import com.sjdddd.sojbackend.model.dto.permission.RolePermissionDTO;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.model.vo.permission.RoleManagementVO;
import com.sjdddd.sojbackend.service.PermissionLogService;
import com.sjdddd.sojbackend.service.RoleService;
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
 * 角色服务实现类
 *
 * @author sjdddd
 */
@Service
@Slf4j
public class RoleServiceImpl extends ServiceImpl<PermissionRoleMapper, PermissionRole> implements RoleService {

    @Resource
    private PermissionRoleMapper permissionRoleMapper;

    @Resource
    private PermissionActionMapper permissionActionMapper;

    @Resource
    private PermissionModuleMapper permissionModuleMapper;

    @Resource
    private PermissionRoleActionMapper permissionRoleActionMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private PermissionLogService permissionLogService;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private ObjectMapper objectMapper;

    // 缓存键前缀
    private static final String ROLE_PERMISSION_CACHE_KEY = "permission:role:";
    private static final String ROLE_LIST_CACHE_KEY = "permission:role_list";

    // 缓存过期时间
    private static final long ROLE_PERMISSION_CACHE_EXPIRE = 60; // 1小时
    private static final long ROLE_LIST_CACHE_EXPIRE = 30; // 30分钟

    @Override
    public List<RoleManagementVO> getAllRoles() {
        try {
            // 先从缓存获取
            String cachedJson = (String) redisTemplate.opsForValue().get(ROLE_LIST_CACHE_KEY);
            if (StringUtils.isNotBlank(cachedJson)) {
                try {
                    TypeReference<List<RoleManagementVO>> typeRef = new TypeReference<List<RoleManagementVO>>() {};
                    return objectMapper.readValue(cachedJson, typeRef);
                } catch (Exception e) {
                    log.warn("反序列化角色列表缓存失败，将从数据库重新获取", e);
                }
            }

            // 从数据库获取
            List<PermissionRole> roles = permissionRoleMapper.selectEnabledRoles();
            List<RoleManagementVO> result = roles.stream()
                .map(this::convertToRoleManagementVO)
                .collect(Collectors.toList());

            // 缓存结果（序列化为JSON字符串）
            try {
                String jsonResult = objectMapper.writeValueAsString(result);
                redisTemplate.opsForValue().set(ROLE_LIST_CACHE_KEY, jsonResult, ROLE_LIST_CACHE_EXPIRE, TimeUnit.MINUTES);
            } catch (Exception e) {
                log.warn("序列化角色列表缓存失败", e);
            }

            return result;

        } catch (Exception e) {
            log.error("获取角色列表失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "获取角色列表失败");
        }
    }

    @Override
    public PermissionRole getRoleByCode(String roleCode) {
        if (StringUtils.isBlank(roleCode)) {
            return null;
        }

        try {
            return permissionRoleMapper.selectByRoleCode(roleCode);
        } catch (Exception e) {
            log.error("根据角色代码获取角色失败, roleCode: {}", roleCode, e);
            return null;
        }
    }

    @Override
    @Transactional
    public Long createRole(String roleName, String roleCode, Integer roleLevel, String description, Long operatorId) {
        // 参数校验
        if (StringUtils.isAnyBlank(roleName, roleCode) || roleLevel == null || operatorId == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }

        // 检查角色代码是否已存在
        ThrowUtils.throwIf(isRoleCodeExists(roleCode, null), ErrorCode.PARAMS_ERROR, "角色代码已存在");

        // 检查操作权限（只有超级管理员可以创建角色）
        User operator = userMapper.selectById(operatorId);
        ThrowUtils.throwIf(operator == null, ErrorCode.NOT_FOUND_ERROR, "操作人不存在");
        // 这里需要检查操作人是否为超级管理员，暂时简化处理

        try {
            PermissionRole role = new PermissionRole();
            role.setRoleName(roleName);
            role.setRoleCode(roleCode);
            role.setRoleLevel(roleLevel);
            role.setDescription(description);
            role.setStatus(1);
            role.setCreateTime(new Date());
            role.setUpdateTime(new Date());

            int result = permissionRoleMapper.insert(role);
            if (result > 0) {
                // 清除角色列表缓存
                redisTemplate.delete(ROLE_LIST_CACHE_KEY);

                // 记录操作日志
                Map<String, Object> details = new HashMap<>();
                details.put("roleName", roleName);
                details.put("roleCode", roleCode);
                details.put("roleLevel", roleLevel);
                details.put("description", description);

                permissionLogService.recordOperationLogAsync(
                    operatorId, operator.getUserName(), "CREATE_ROLE",
                    "role", role.getId(), roleName, details, true, null, null, null
                );

                return role.getId();
            }

            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "创建角色失败");

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("创建角色失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "创建角色失败");
        }
    }

    @Override
    @Transactional
    public boolean updateRole(Long roleId, String roleName, String description, Long operatorId) {
        if (roleId == null || StringUtils.isBlank(roleName) || operatorId == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }

        try {
            PermissionRole existingRole = permissionRoleMapper.selectById(roleId);
            ThrowUtils.throwIf(existingRole == null, ErrorCode.NOT_FOUND_ERROR, "角色不存在");

            // 记录更新前的信息
            String oldRoleName = existingRole.getRoleName();
            String oldDescription = existingRole.getDescription();

            PermissionRole updateRole = new PermissionRole();
            updateRole.setId(roleId);
            updateRole.setRoleName(roleName);
            updateRole.setDescription(description);
            updateRole.setUpdateTime(new Date());

            int result = permissionRoleMapper.updateById(updateRole);
            if (result > 0) {
                // 清除缓存
                redisTemplate.delete(ROLE_LIST_CACHE_KEY);
                refreshRolePermissionCache(existingRole.getRoleCode());

                // 记录操作日志
                User operator = userMapper.selectById(operatorId);
                Map<String, Object> details = new HashMap<>();
                details.put("oldRoleName", oldRoleName);
                details.put("newRoleName", roleName);
                details.put("oldDescription", oldDescription);
                details.put("newDescription", description);

                permissionLogService.recordOperationLogAsync(
                    operatorId, operator != null ? operator.getUserName() : "未知用户", "UPDATE_ROLE",
                    "role", roleId, roleName, details, true, null, null, null
                );

                return true;
            }

            return false;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("更新角色失败, roleId: {}", roleId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "更新角色失败");
        }
    }

    @Override
    @Transactional
    public boolean deleteRole(Long roleId, Long operatorId) {
        if (roleId == null || operatorId == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }

        try {
            PermissionRole role = permissionRoleMapper.selectById(roleId);
            ThrowUtils.throwIf(role == null, ErrorCode.NOT_FOUND_ERROR, "角色不存在");

            // 检查是否有用户使用该角色
            Long userCount = getUserCountByRole(roleId);
            ThrowUtils.throwIf(userCount > 0, ErrorCode.OPERATION_ERROR, "该角色下还有用户，无法删除");

            // 软删除角色
            PermissionRole deleteRole = new PermissionRole();
            deleteRole.setId(roleId);
            deleteRole.setIsDelete(1);
            deleteRole.setUpdateTime(new Date());

            int result = permissionRoleMapper.updateById(deleteRole);
            if (result > 0) {
                // 删除角色权限关联
                QueryWrapper<PermissionRoleAction> deleteWrapper = new QueryWrapper<>();
                deleteWrapper.eq("roleId", roleId);
                permissionRoleActionMapper.delete(deleteWrapper);

                // 清除缓存
                redisTemplate.delete(ROLE_LIST_CACHE_KEY);
                refreshRolePermissionCache(role.getRoleCode());

                // 记录操作日志
                User operator = userMapper.selectById(operatorId);
                Map<String, Object> details = new HashMap<>();
                details.put("roleId", roleId);
                details.put("roleName", role.getRoleName());
                details.put("roleCode", role.getRoleCode());

                permissionLogService.recordOperationLogAsync(
                    operatorId, operator != null ? operator.getUserName() : "未知用户", "DELETE_ROLE",
                    "role", roleId, role.getRoleName(), details, true, null, null, null
                );

                return true;
            }

            return false;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("删除角色失败, roleId: {}", roleId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "删除角色失败");
        }
    }

    @Override
    public RolePermissionDTO getRolePermissions(String roleCode) {
        if (StringUtils.isBlank(roleCode)) {
            return null;
        }

        try {
            PermissionRole role = getRoleByCode(roleCode);
            if (role == null) {
                return null;
            }

            RolePermissionDTO dto = new RolePermissionDTO();
            BeanUtils.copyProperties(role, dto);

            // 获取角色权限
            List<String> permissionCodes = getRolePermissionCodes(roleCode);
            dto.setPermissionCodes(permissionCodes);

            // 获取权限详情（按模块组织）
            List<RolePermissionDTO.ModulePermission> modulePermissions = getModulePermissions(role.getId());
            dto.setModulePermissions(modulePermissions);

            return dto;

        } catch (Exception e) {
            log.error("获取角色权限失败, roleCode: {}", roleCode, e);
            return null;
        }
    }

    @Override
    @Transactional
    public boolean configureRolePermissions(Long roleId, List<Long> actionIds, Long operatorId) {
        if (roleId == null || actionIds == null || operatorId == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }

        try {
            PermissionRole role = permissionRoleMapper.selectById(roleId);
            ThrowUtils.throwIf(role == null, ErrorCode.NOT_FOUND_ERROR, "角色不存在");

            // 删除现有权限配置
            QueryWrapper<PermissionRoleAction> deleteWrapper = new QueryWrapper<>();
            deleteWrapper.eq("roleId", roleId);
            permissionRoleActionMapper.delete(deleteWrapper);

            // 添加新的权限配置
            if (!actionIds.isEmpty()) {
                List<PermissionRoleAction> roleActions = actionIds.stream()
                    .map(actionId -> {
                        PermissionRoleAction roleAction = new PermissionRoleAction();
                        roleAction.setRoleId(roleId);
                        roleAction.setActionId(actionId);
                        roleAction.setCreateTime(new Date());
                        return roleAction;
                    })
                    .collect(Collectors.toList());

                // 批量插入
                roleActions.forEach(permissionRoleActionMapper::insert);
            }

            // 清除缓存
            refreshRolePermissionCache(role.getRoleCode());

            Map<String, Object> map = new HashMap<>();
            map.put("actionIds", actionIds);

            // 记录操作日志
            permissionLogService.recordPermissionConfigLog(operatorId, roleId, "CONFIGURE_PERMISSION",
                map, null);

            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("配置角色权限失败, roleId: {}", roleId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "配置角色权限失败");
        }
    }

    @Override
    @Transactional
    public boolean addRolePermissions(Long roleId, List<Long> actionIds, Long operatorId) {
        if (roleId == null || actionIds == null || actionIds.isEmpty() || operatorId == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }

        try {
            PermissionRole role = permissionRoleMapper.selectById(roleId);
            ThrowUtils.throwIf(role == null, ErrorCode.NOT_FOUND_ERROR, "角色不存在");

            // 获取现有权限
            QueryWrapper<PermissionRoleAction> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("roleId", roleId);
            List<PermissionRoleAction> existingActions = permissionRoleActionMapper.selectList(queryWrapper);
            Set<Long> existingActionIds = existingActions.stream()
                .map(PermissionRoleAction::getActionId)
                .collect(Collectors.toSet());

            // 筛选出需要新增的权限
            List<Long> newActionIds = actionIds.stream()
                .filter(actionId -> !existingActionIds.contains(actionId))
                .collect(Collectors.toList());

            if (!newActionIds.isEmpty()) {
                List<PermissionRoleAction> newRoleActions = newActionIds.stream()
                    .map(actionId -> {
                        PermissionRoleAction roleAction = new PermissionRoleAction();
                        roleAction.setRoleId(roleId);
                        roleAction.setActionId(actionId);
                        roleAction.setCreateTime(new Date());
                        return roleAction;
                    })
                    .collect(Collectors.toList());

                // 批量插入
                newRoleActions.forEach(permissionRoleActionMapper::insert);

                // 清除缓存
                refreshRolePermissionCache(role.getRoleCode());

                Map<String, Object> map = new HashMap<>();
                map.put("addedActionIds", newActionIds);

                // 记录操作日志
                permissionLogService.recordPermissionConfigLog(operatorId, roleId, "ADD_PERMISSION",
                    map, null);
            }

            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("添加角色权限失败, roleId: {}", roleId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "添加角色权限失败");
        }
    }

    @Override
    @Transactional
    public boolean removeRolePermissions(Long roleId, List<Long> actionIds, Long operatorId) {
        if (roleId == null || actionIds == null || actionIds.isEmpty() || operatorId == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }

        try {
            PermissionRole role = permissionRoleMapper.selectById(roleId);
            ThrowUtils.throwIf(role == null, ErrorCode.NOT_FOUND_ERROR, "角色不存在");

            // 删除指定权限
            QueryWrapper<PermissionRoleAction> deleteWrapper = new QueryWrapper<>();
            deleteWrapper.eq("roleId", roleId).in("actionId", actionIds);
            int result = permissionRoleActionMapper.delete(deleteWrapper);

            if (result > 0) {
                // 清除缓存
                refreshRolePermissionCache(role.getRoleCode());

                Map<String, Object> map = new HashMap<>();
                map.put("removedActionIds", actionIds);
                // 记录操作日志
                permissionLogService.recordPermissionConfigLog(operatorId, roleId, "REMOVE_PERMISSION",
                    map, null);
            }

            return result > 0;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("移除角色权限失败, roleId: {}", roleId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "移除角色权限失败");
        }
    }

    @Override
    public boolean roleHasPermission(String roleCode, String actionCode) {
        if (StringUtils.isAnyBlank(roleCode, actionCode)) {
            return false;
        }

        try {
            Set<String> rolePermissions = getRolePermissionSet(roleCode);
            return rolePermissions.contains(actionCode);
        } catch (Exception e) {
            log.error("检查角色权限失败, roleCode: {}, actionCode: {}", roleCode, actionCode, e);
            return false;
        }
    }

    @Override
    public List<String> getRolePermissionCodes(String roleCode) {
        if (StringUtils.isBlank(roleCode)) {
            return Collections.emptyList();
        }

        try {
            Set<String> permissionSet = getRolePermissionSet(roleCode);
            return new ArrayList<>(permissionSet);
        } catch (Exception e) {
            log.error("获取角色权限代码失败, roleCode: {}", roleCode, e);
            return Collections.emptyList();
        }
    }

    @Override
    public Long getUserCountByRole(Long roleId) {
        if (roleId == null) {
            return 0L;
        }

        try {
            return permissionRoleMapper.countUserByRoleId(roleId);
        } catch (Exception e) {
            log.error("统计角色用户数量失败, roleId: {}", roleId, e);
            return 0L;
        }
    }

    @Override
    public boolean isRoleCodeExists(String roleCode, Long excludeRoleId) {
        if (StringUtils.isBlank(roleCode)) {
            return false;
        }

        try {
            QueryWrapper<PermissionRole> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("roleCode", roleCode).eq("isDelete", 0);
            if (excludeRoleId != null) {
                queryWrapper.ne("id", excludeRoleId);
            }

            return permissionRoleMapper.selectCount(queryWrapper) > 0;
        } catch (Exception e) {
            log.error("检查角色代码是否存在失败, roleCode: {}", roleCode, e);
            return false;
        }
    }

    @Override
    public boolean isValidRoleLevel(Integer roleLevel, Integer operatorRoleLevel) {
        if (roleLevel == null || operatorRoleLevel == null) {
            return false;
        }

        // 只能创建级别低于自己的角色
        return roleLevel < operatorRoleLevel;
    }

    @Override
    public void refreshRolePermissionCache(String roleCode) {
        if (StringUtils.isNotBlank(roleCode)) {
            String cacheKey = ROLE_PERMISSION_CACHE_KEY + roleCode;
            redisTemplate.delete(cacheKey);
        }
    }

    @Override
    public void batchRefreshRolePermissionCache(List<String> roleCodes) {
        if (roleCodes != null && !roleCodes.isEmpty()) {
            List<String> cacheKeys = roleCodes.stream()
                .map(roleCode -> ROLE_PERMISSION_CACHE_KEY + roleCode)
                .collect(Collectors.toList());
            redisTemplate.delete(cacheKeys);
        }
    }

    @Override
    public List<String> getRoleHierarchy(String roleCode) {
        if (StringUtils.isBlank(roleCode)) {
            return Collections.emptyList();
        }

        try {
            PermissionRole role = getRoleByCode(roleCode);
            if (role == null) {
                return Collections.emptyList();
            }

            // 获取所有角色，按级别排序
            List<PermissionRole> allRoles = permissionRoleMapper.selectEnabledRoles();

            // 返回当前角色及其上级角色
            return allRoles.stream()
                .filter(r -> r.getRoleLevel() >= role.getRoleLevel())
                .sorted(Comparator.comparing(PermissionRole::getRoleLevel))
                .map(PermissionRole::getRoleCode)
                .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("获取角色层级失败, roleCode: {}", roleCode, e);
            return Collections.emptyList();
        }
    }

    @Override
    public List<com.sjdddd.sojbackend.model.vo.permission.PermissionActionVO> getRoleActions(Long roleId) {
        if (roleId == null || roleId <= 0) {
            return Collections.emptyList();
        }

        try {
            // 验证角色是否存在
            PermissionRole role = permissionRoleMapper.selectById(roleId);
            if (role == null || role.getIsDelete() == 1) {
                log.warn("角色不存在或已删除, roleId: {}", roleId);
                return Collections.emptyList();
            }

            // 从数据库获取角色的详细权限操作信息
            List<com.sjdddd.sojbackend.model.vo.permission.PermissionActionVO> actions = 
                permissionRoleActionMapper.selectActionDetailsByRoleId(roleId);
            
            log.info("成功获取角色权限操作列表, roleId: {}, actionCount: {}", roleId, actions.size());
            return actions;

        } catch (Exception e) {
            log.error("获取角色权限操作失败, roleId: {}", roleId, e);
            return Collections.emptyList();
        }
    }

    // 私有辅助方法

    private RoleManagementVO convertToRoleManagementVO(PermissionRole role) {
        RoleManagementVO vo = new RoleManagementVO();
        BeanUtils.copyProperties(role, vo);

        // 获取用户数量
        Long userCount = getUserCountByRole(role.getId());
        vo.setUserCount(userCount);

        // 获取权限数量
        Long permissionCount = permissionRoleMapper.countPermissionByRoleId(role.getId());
        vo.setPermissionCount(permissionCount);

        return vo;
    }

    private Set<String> getRolePermissionSet(String roleCode) {
        // 先从缓存获取
        String cacheKey = ROLE_PERMISSION_CACHE_KEY + roleCode;
        try {
            String cachedJson = (String) redisTemplate.opsForValue().get(cacheKey);
            if (StringUtils.isNotBlank(cachedJson)) {
                return objectMapper.readValue(cachedJson, new TypeReference<HashSet<String>>() {});
            }
        } catch (Exception e) {
            log.error("从缓存获取角色权限失败, roleCode: {}", roleCode, e);
        }

        // 从数据库加载
        Set<String> permissions = loadRolePermissionsFromDB(roleCode);

        // 缓存结果 - 将HashSet转换为JSON字符串存储
        try {
            String jsonValue = objectMapper.writeValueAsString(permissions);
            redisTemplate.opsForValue().set(cacheKey, jsonValue, ROLE_PERMISSION_CACHE_EXPIRE, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.error("缓存角色权限失败, roleCode: {}", roleCode, e);
        }

        return permissions;
    }

    private Set<String> loadRolePermissionsFromDB(String roleCode) {
        try {
            PermissionRole role = getRoleByCode(roleCode);
            if (role == null) {
                return new HashSet<>();
            }

            // 查询角色权限
            QueryWrapper<PermissionRoleAction> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("roleId", role.getId());
            List<PermissionRoleAction> roleActions = permissionRoleActionMapper.selectList(queryWrapper);

            if (roleActions.isEmpty()) {
                return new HashSet<>();
            }

            List<Long> actionIds = roleActions.stream()
                .map(PermissionRoleAction::getActionId)
                .collect(Collectors.toList());

            // 查询权限操作信息
            List<PermissionAction> actions = permissionActionMapper.selectBatchIds(actionIds);

            return actions.stream()
                .filter(action -> action.getIsDelete() == 0)
                .map(action -> {
                    // 查询模块信息构建完整的权限代码
                    PermissionModule module = permissionModuleMapper.selectById(action.getModuleId());
                    return module != null && !action.getActionCode().contains(":")
                            ? module.getModuleCode() + ":" + action.getActionCode() : action.getActionCode();
                })
                .collect(Collectors.toSet());

        } catch (Exception e) {
            log.error("从数据库加载角色权限失败, roleCode: {}", roleCode, e);
            return new HashSet<>();
        }
    }

    private List<RolePermissionDTO.ModulePermission> getModulePermissions(Long roleId) {
        try {
            // 查询角色权限
            QueryWrapper<PermissionRoleAction> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("roleId", roleId);
            List<PermissionRoleAction> roleActions = permissionRoleActionMapper.selectList(queryWrapper);

            if (roleActions.isEmpty()) {
                return Collections.emptyList();
            }

            List<Long> actionIds = roleActions.stream()
                .map(PermissionRoleAction::getActionId)
                .collect(Collectors.toList());

            // 查询权限操作信息
            List<PermissionAction> actions = permissionActionMapper.selectBatchIds(actionIds);

            // 按模块分组
            Map<Long, List<PermissionAction>> moduleActionMap = actions.stream()
                .filter(action -> action.getIsDelete() == 0)
                .collect(Collectors.groupingBy(PermissionAction::getModuleId));

            List<RolePermissionDTO.ModulePermission> result = new ArrayList<>();
            for (Map.Entry<Long, List<PermissionAction>> entry : moduleActionMap.entrySet()) {
                Long moduleId = entry.getKey();
                List<PermissionAction> moduleActions = entry.getValue();

                PermissionModule module = permissionModuleMapper.selectById(moduleId);
                if (module != null && module.getIsDelete() == 0) {
                    RolePermissionDTO.ModulePermission modulePermission = new RolePermissionDTO.ModulePermission();
                    modulePermission.setModuleId(moduleId);
                    modulePermission.setModuleCode(module.getModuleCode());
                    modulePermission.setModuleName(module.getModuleName());

                    List<String> actionCodes = moduleActions.stream()
                        .map(PermissionAction::getActionCode)
                        .collect(Collectors.toList());
                    modulePermission.setActions(actionCodes);

                    result.add(modulePermission);
                }
            }

            return result;

        } catch (Exception e) {
            log.error("获取模块权限失败, roleId: {}", roleId, e);
            return Collections.emptyList();
        }
    }
}
