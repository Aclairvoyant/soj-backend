package com.sjdddd.sojbackend.manager;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.mapper.*;
import com.sjdddd.sojbackend.model.dto.permission.UserPermissionDTO;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.utils.RedisKeyScanner;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 权限缓存管理器 - 统一管理权限相关的缓存操作
 * 
 * @author sjdddd
 */
@Service
@Slf4j
public class PermissionCacheManager {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private RedisKeyScanner redisKeyScanner;

    @Resource
    private UserMapper userMapper;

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
    private ObjectMapper objectMapper;

    // 缓存键前缀
    private static final String USER_PERMISSION_CACHE_KEY = "permission:user:";
    private static final String ROLE_PERMISSION_CACHE_KEY = "permission:role:";
    private static final String RESOURCE_PERMISSION_CACHE_KEY = "permission:resource:";
    private static final String CACHE_STATS_KEY = "permission:stats:";

    // 缓存过期时间
    private static final long USER_PERMISSION_CACHE_EXPIRE = 30; // 30分钟
    private static final long ROLE_PERMISSION_CACHE_EXPIRE = 60; // 1小时
    private static final long RESOURCE_PERMISSION_CACHE_EXPIRE = 15; // 15分钟

    /**
     * 获取用户权限缓存
     */
    public UserPermissionDTO getUserPermissionFromCache(Long userId) {
        if (userId == null) {
            return null;
        }

        try {
            String cacheKey = USER_PERMISSION_CACHE_KEY + userId;
            String cachedData = (String) redisTemplate.opsForValue().get(cacheKey);
            
            if (StringUtils.isNotBlank(cachedData)) {
                incrementCacheHitCount("user");
                return objectMapper.readValue(cachedData, UserPermissionDTO.class);
            }
            
            incrementCacheMissCount("user");
            return null;
        } catch (Exception e) {
            log.error("从缓存获取用户权限失败, userId: {}", userId, e);
            return null;
        }
    }

    /**
     * 缓存用户权限信息
     */
    public void cacheUserPermission(Long userId, UserPermissionDTO userPermission) {
        if (userId == null || userPermission == null) {
            return;
        }

        try {
            String cacheKey = USER_PERMISSION_CACHE_KEY + userId;
            String jsonData = objectMapper.writeValueAsString(userPermission);
            redisTemplate.opsForValue().set(cacheKey, jsonData, USER_PERMISSION_CACHE_EXPIRE, TimeUnit.MINUTES);
            log.debug("缓存用户权限成功, userId: {}", userId);
        } catch (Exception e) {
            log.error("缓存用户权限失败, userId: {}", userId, e);
        }
    }

    /**
     * 获取角色权限缓存
     */
    public Set<String> getRolePermissionFromCache(String roleCode) {
        if (StringUtils.isBlank(roleCode)) {
            return null;
        }

        try {
            String cacheKey = ROLE_PERMISSION_CACHE_KEY + roleCode;
            String cachedJson = (String) redisTemplate.opsForValue().get(cacheKey);
            
            if (StringUtils.isNotBlank(cachedJson)) {
                incrementCacheHitCount("role");
                return objectMapper.readValue(cachedJson, new TypeReference<HashSet<String>>() {});
            }
            
            incrementCacheMissCount("role");
            return null;
        } catch (Exception e) {
            log.error("从缓存获取角色权限失败, roleCode: {}", roleCode, e);
            return null;
        }
    }

    /**
     * 缓存角色权限信息
     */
    public void cacheRolePermission(String roleCode, Set<String> permissions) {
        if (StringUtils.isBlank(roleCode) || permissions == null) {
            return;
        }

        try {
            String cacheKey = ROLE_PERMISSION_CACHE_KEY + roleCode;
            // 将HashSet转换为JSON字符串存储
            String jsonValue = objectMapper.writeValueAsString(permissions);
            redisTemplate.opsForValue().set(cacheKey, jsonValue, ROLE_PERMISSION_CACHE_EXPIRE, TimeUnit.MINUTES);
            log.debug("缓存角色权限成功, roleCode: {}, permissions count: {}", roleCode, permissions.size());
        } catch (Exception e) {
            log.error("缓存角色权限失败, roleCode: {}", roleCode, e);
        }
    }

    /**
     * 获取资源权限缓存
     */
    public Boolean getResourcePermissionFromCache(String resourceType, Long resourceId, Long userId, String actionCode) {
        if (StringUtils.isBlank(resourceType) || resourceId == null || userId == null || StringUtils.isBlank(actionCode)) {
            return null;
        }

        try {
            String cacheKey = RESOURCE_PERMISSION_CACHE_KEY + resourceType + ":" + resourceId + ":" + userId + ":" + actionCode;
            Boolean cachedResult = (Boolean) redisTemplate.opsForValue().get(cacheKey);
            
            if (cachedResult != null) {
                incrementCacheHitCount("resource");
                return cachedResult;
            }
            
            incrementCacheMissCount("resource");
            return null;
        } catch (Exception e) {
            log.error("从缓存获取资源权限失败, resourceType: {}, resourceId: {}, userId: {}, actionCode: {}", 
                     resourceType, resourceId, userId, actionCode, e);
            return null;
        }
    }

    /**
     * 缓存资源权限结果
     */
    public void cacheResourcePermission(String resourceType, Long resourceId, Long userId, String actionCode, boolean hasPermission) {
        if (StringUtils.isBlank(resourceType) || resourceId == null || userId == null || StringUtils.isBlank(actionCode)) {
            return;
        }

        try {
            String cacheKey = RESOURCE_PERMISSION_CACHE_KEY + resourceType + ":" + resourceId + ":" + userId + ":" + actionCode;
            redisTemplate.opsForValue().set(cacheKey, hasPermission, RESOURCE_PERMISSION_CACHE_EXPIRE, TimeUnit.MINUTES);
            log.debug("缓存资源权限成功, resourceType: {}, resourceId: {}, userId: {}, actionCode: {}, result: {}", 
                     resourceType, resourceId, userId, actionCode, hasPermission);
        } catch (Exception e) {
            log.error("缓存资源权限失败, resourceType: {}, resourceId: {}, userId: {}, actionCode: {}", 
                     resourceType, resourceId, userId, actionCode, e);
        }
    }

    /**
     * 从数据库加载角色权限
     */
    public Set<String> loadRolePermissionsFromDB(String roleCode) {
        if (StringUtils.isBlank(roleCode)) {
            return new HashSet<>();
        }

        try {
            // 获取角色信息
            PermissionRole role = permissionRoleMapper.selectByRoleCode(roleCode);
            if (role == null || role.getIsDelete() == 1) {
                log.debug("角色不存在或已删除, roleCode: {}", roleCode);
                return new HashSet<>();
            }

            // 获取角色关联的权限操作ID列表
            List<Long> actionIds = permissionRoleActionMapper.selectActionIdsByRoleCode(roleCode);
            if (actionIds.isEmpty()) {
                log.debug("角色无权限配置, roleCode: {}", roleCode);
                return new HashSet<>();
            }

            // 获取权限操作详情并组装完整 "moduleCode:actionCode" 权限码
            List<PermissionAction> actions = permissionActionMapper.selectBatchIds(actionIds);
            Set<Long> moduleIds = actions.stream()
                .filter(action -> action.getIsDelete() == 0 && action.getModuleId() != null)
                .map(PermissionAction::getModuleId)
                .collect(Collectors.toSet());
            Map<Long, String> moduleCodeMap = moduleIds.isEmpty()
                ? Collections.emptyMap()
                : permissionModuleMapper.selectBatchIds(moduleIds).stream()
                    .filter(module -> module.getIsDelete() == 0)
                    .collect(Collectors.toMap(PermissionModule::getId, PermissionModule::getModuleCode, (a, b) -> a));

            Set<String> permissions = actions.stream()
                .filter(action -> action.getIsDelete() == 0)
                .map(action -> {
                    String actionCode = action.getActionCode();
                    if (StringUtils.isBlank(actionCode)) {
                        return null;
                    }
                    if (actionCode.contains(":")) {
                        return actionCode;
                    }
                    String moduleCode = moduleCodeMap.get(action.getModuleId());
                    return StringUtils.isNotBlank(moduleCode) ? moduleCode + ":" + actionCode : actionCode;
                })
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toSet());

            log.debug("从数据库加载角色权限, roleCode: {}, permissions count: {}", roleCode, permissions.size());
            return permissions;
            
        } catch (Exception e) {
            log.error("从数据库加载角色权限失败, roleCode: {}", roleCode, e);
            return new HashSet<>();
        }
    }

    /**
     * 从数据库加载用户完整权限信息
     */
    public UserPermissionDTO loadUserPermissionFromDB(Long userId) {
        if (userId == null) {
            return null;
        }

        try {
            // 获取用户信息
            User user = userMapper.selectById(userId);
            if (user == null || user.getIsDelete() == 1) {
                return null;
            }

            UserPermissionDTO dto = new UserPermissionDTO();
            dto.setUserId(userId);
            dto.setUserName(user.getUserName());

            // 获取用户角色信息
            if (StringUtils.isNotBlank(user.getUserRole())) {
                PermissionRole role = permissionRoleMapper.selectByRoleCode(user.getUserRole());
                if (role != null && Integer.valueOf(1).equals(role.getStatus()) && Integer.valueOf(0).equals(role.getIsDelete())) {
                    dto.setRoleId(role.getId());
                    dto.setRoleCode(role.getRoleCode());
                    dto.setRoleLevel(role.getRoleLevel());
                    dto.setRoleName(role.getRoleName());
                    
                    // 加载角色权限
                    Set<String> rolePermissions = loadRolePermissionsFromDB(role.getRoleCode());
                    
                    // 构建模块权限结构
                    List<UserPermissionDTO.ModulePermissionDTO> modulePermissions = buildModulePermissions(rolePermissions);
                    dto.setPermissions(modulePermissions);
                }
            }

            // 加载用户特定资源权限
            try {
                QueryWrapper<PermissionUserResource> userResourceWrapper = new QueryWrapper<>();
                userResourceWrapper.eq("userId", userId)
                    .eq("granted", 1)
                    .eq("isDelete", 0)
                    .and(wrapper -> wrapper.isNull("expireTime").or().gt("expireTime", new Date()));
                List<PermissionUserResource> userResources = permissionUserResourceMapper.selectList(userResourceWrapper);
                
                if (!userResources.isEmpty()) {
                    List<UserPermissionDTO.ResourcePermission> resourcePermissions = userResources.stream()
                        .map(ur -> {
                            UserPermissionDTO.ResourcePermission rp = new UserPermissionDTO.ResourcePermission();
                            rp.setResourceType(ur.getResourceType());
                            rp.setResourceId(ur.getResourceId());
                            rp.setActionCode(ur.getActionCode());
                            rp.setGranted(ur.getGranted() == 1);
                            rp.setExpireTime(ur.getExpireTime());
                            return rp;
                        })
                        .collect(Collectors.toList());
                    dto.setResourcePermissions(resourcePermissions);
                }
            } catch (Exception e) {
                log.warn("加载用户资源权限失败, userId: {}", userId, e);
            }

            log.debug("从数据库加载用户权限完成, userId: {}, roleCode: {}", userId, dto.getRoleCode());
            return dto;
            
        } catch (Exception e) {
            log.error("从数据库加载用户权限失败, userId: {}", userId, e);
            return null;
        }
    }

    /**
     * 构建模块权限结构
     */
    private List<UserPermissionDTO.ModulePermissionDTO> buildModulePermissions(Set<String> permissions) {
        try {
            // 获取所有启用的模块
            QueryWrapper<PermissionModule> moduleWrapper = new QueryWrapper<>();
            moduleWrapper.eq("isDelete", 0);
            List<PermissionModule> modules = permissionModuleMapper.selectList(moduleWrapper);

            // 获取所有启用的操作
            QueryWrapper<PermissionAction> actionWrapper = new QueryWrapper<>();
            actionWrapper.eq("isDelete", 0);
            List<PermissionAction> actions = permissionActionMapper.selectList(actionWrapper);

            Map<Long, String> moduleCodeMap = modules.stream()
                .collect(Collectors.toMap(PermissionModule::getId, PermissionModule::getModuleCode, (a, b) -> a));

            // 按模块分组权限（兼容 "module:action" 完整权限码与通配符）
            Map<Long, List<PermissionAction>> moduleActionMap = actions.stream()
                .filter(action -> {
                    String actionCode = action.getActionCode();
                    if (StringUtils.isBlank(actionCode)) {
                        return false;
                    }
                    if (permissions.contains("*:*") || permissions.contains(actionCode)) {
                        return true;
                    }
                    String moduleCode = moduleCodeMap.get(action.getModuleId());
                    return StringUtils.isNotBlank(moduleCode)
                        && (permissions.contains(moduleCode + ":" + actionCode) || permissions.contains(moduleCode + ":*"));
                })
                .collect(Collectors.groupingBy(PermissionAction::getModuleId));

            // 构建模块权限DTO列表
            List<UserPermissionDTO.ModulePermissionDTO> result = new ArrayList<>();
            
            for (PermissionModule module : modules) {
                List<PermissionAction> moduleActions = moduleActionMap.get(module.getId());
                if (moduleActions != null && !moduleActions.isEmpty()) {
                    UserPermissionDTO.ModulePermissionDTO moduleDto = new UserPermissionDTO.ModulePermissionDTO();
                    moduleDto.setModuleCode(module.getModuleCode());
                    moduleDto.setModuleName(module.getModuleName());

                    // 构建操作权限列表
                    List<String> actionCodes = moduleActions.stream()
                        .map(PermissionAction::getActionCode)
                        .collect(Collectors.toList());
                    
                    moduleDto.setActions(actionCodes);
                    result.add(moduleDto);
                }
            }
            
            return result;
                
        } catch (Exception e) {
            log.error("构建模块权限结构失败", e);
            return new ArrayList<>();
        }
    }

    /**
     * 清除用户权限缓存
     */
    public void clearUserPermissionCache(Long userId) {
        if (userId == null) {
            return;
        }

        try {
            String cacheKey = USER_PERMISSION_CACHE_KEY + userId;
            redisTemplate.delete(cacheKey);
            log.debug("清除用户权限缓存, userId: {}", userId);
        } catch (Exception e) {
            log.error("清除用户权限缓存失败, userId: {}", userId, e);
        }
    }

    /**
     * 清除角色权限缓存
     */
    public void clearRolePermissionCache(String roleCode) {
        if (StringUtils.isBlank(roleCode)) {
            return;
        }

        try {
            String cacheKey = ROLE_PERMISSION_CACHE_KEY + roleCode;
            redisTemplate.delete(cacheKey);
            log.debug("清除角色权限缓存, roleCode: {}", roleCode);
        } catch (Exception e) {
            log.error("清除角色权限缓存失败, roleCode: {}", roleCode, e);
        }
    }

    /**
     * 清除资源权限缓存
     */
    public void clearResourcePermissionCache(String resourceType, Long resourceId) {
        if (StringUtils.isBlank(resourceType) || resourceId == null) {
            return;
        }

        try {
            String pattern = RESOURCE_PERMISSION_CACHE_KEY + resourceType + ":" + resourceId + ":*";
            Set<String> keys = redisKeyScanner.scanKeys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.debug("清除资源权限缓存, resourceType: {}, resourceId: {}, keys count: {}", 
                         resourceType, resourceId, keys.size());
            }
        } catch (Exception e) {
            log.error("清除资源权限缓存失败, resourceType: {}, resourceId: {}", resourceType, resourceId, e);
        }
    }

    /**
     * 清除用户相关的所有缓存（用户权限变更时调用）
     */
    public void clearAllUserRelatedCache(Long userId) {
        if (userId == null) {
            return;
        }

        try {
            // 清除用户权限缓存
            clearUserPermissionCache(userId);
            
            // 清除用户相关的资源权限缓存
            String pattern = RESOURCE_PERMISSION_CACHE_KEY + "*:" + userId + ":*";
            Set<String> keys = redisKeyScanner.scanKeys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.debug("清除用户相关资源权限缓存, userId: {}, keys count: {}", userId, keys.size());
            }
        } catch (Exception e) {
            log.error("清除用户相关缓存失败, userId: {}", userId, e);
        }
    }

    /**
     * 缓存预热 - 预加载热点用户和角色的权限信息
     */
    public void warmUpCache() {
        try {
            log.info("开始权限缓存预热...");
            
            // 预加载所有角色权限
            List<PermissionRole> roles = permissionRoleMapper.selectList(null);
            for (PermissionRole role : roles) {
                if (role.getIsDelete() == 0) {
                    Set<String> permissions = loadRolePermissionsFromDB(role.getRoleCode());
                    cacheRolePermission(role.getRoleCode(), permissions);
                }
            }
            
            log.info("权限缓存预热完成, 预热角色数: {}", roles.size());
        } catch (Exception e) {
            log.error("权限缓存预热失败", e);
        }
    }

    /**
     * 增加缓存命中次数
     */
    private void incrementCacheHitCount(String cacheType) {
        try {
            String key = CACHE_STATS_KEY + cacheType + ":hit";
            redisTemplate.opsForValue().increment(key);
        } catch (Exception e) {
            log.debug("记录缓存命中统计失败", e);
        }
    }

    /**
     * 增加缓存未命中次数
     */
    private void incrementCacheMissCount(String cacheType) {
        try {
            String key = CACHE_STATS_KEY + cacheType + ":miss";
            redisTemplate.opsForValue().increment(key);
        } catch (Exception e) {
            log.debug("记录缓存未命中统计失败", e);
        }
    }

    /**
     * 获取缓存统计信息
     */
    public Map<String, Object> getCacheStats() {
        Map<String, Object> stats = new HashMap<>();
        
        try {
            String[] cacheTypes = {"user", "role", "resource"};
            
            for (String type : cacheTypes) {
                String hitKey = CACHE_STATS_KEY + type + ":hit";
                String missKey = CACHE_STATS_KEY + type + ":miss";
                
                // 从Redis获取值并安全转换为Long
                Long hitCount = convertToLong(redisTemplate.opsForValue().get(hitKey));
                Long missCount = convertToLong(redisTemplate.opsForValue().get(missKey));
                
                hitCount = hitCount != null ? hitCount : 0L;
                missCount = missCount != null ? missCount : 0L;
                
                long totalCount = hitCount + missCount;
                double hitRate = totalCount > 0 ? (double) hitCount / totalCount * 100 : 0.0;
                
                Map<String, Object> typeStats = new HashMap<>();
                typeStats.put("hitCount", hitCount);
                typeStats.put("missCount", missCount);
                typeStats.put("totalCount", totalCount);
                typeStats.put("hitRate", String.format("%.2f%%", hitRate));
                
                stats.put(type + "Cache", typeStats);
            }
            
            // 添加缓存大小统计
            stats.put("userPermissionCacheSize", getCacheSize(USER_PERMISSION_CACHE_KEY + "*"));
            stats.put("rolePermissionCacheSize", getCacheSize(ROLE_PERMISSION_CACHE_KEY + "*"));
            stats.put("resourcePermissionCacheSize", getCacheSize(RESOURCE_PERMISSION_CACHE_KEY + "*"));
            
        } catch (Exception e) {
            log.error("获取缓存统计信息失败", e);
        }
        
        return stats;
    }

    /**
     * 获取缓存大小
     */
    private long getCacheSize(String pattern) {
        try {
            Set<String> keys = redisKeyScanner.scanKeys(pattern);
            return keys != null ? keys.size() : 0;
        } catch (Exception e) {
            log.debug("获取缓存大小失败, pattern: {}", pattern, e);
            return 0;
        }
    }

    /**
     * 批量缓存用户权限（性能优化）
     */
    public void batchCacheUserPermissions(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }

        try {
            log.info("开始批量缓存用户权限, 用户数量: {}", userIds.size());
            
            // 分批处理，避免一次性处理太多数据
            int batchSize = 50;
            for (int i = 0; i < userIds.size(); i += batchSize) {
                int endIndex = Math.min(i + batchSize, userIds.size());
                List<Long> batchUserIds = userIds.subList(i, endIndex);
                
                // 并行处理每批用户
                batchUserIds.parallelStream().forEach(userId -> {
                    try {
                        UserPermissionDTO userPermission = loadUserPermissionFromDB(userId);
                        if (userPermission != null) {
                            cacheUserPermission(userId, userPermission);
                        }
                    } catch (Exception e) {
                        log.warn("批量缓存用户权限失败, userId: {}", userId, e);
                    }
                });
            }
            
            log.info("批量缓存用户权限完成, 处理用户数量: {}", userIds.size());
            
        } catch (Exception e) {
            log.error("批量缓存用户权限失败", e);
        }
    }

    /**
     * 缓存用户权限列表（优化版本）
     */
    public void cacheUserPermissions(Long userId, List<String> permissions) {
        if (userId == null || permissions == null) {
            return;
        }

        try {
            String cacheKey = USER_PERMISSION_CACHE_KEY + userId + ":list";
            String jsonData = objectMapper.writeValueAsString(permissions);
            redisTemplate.opsForValue().set(cacheKey, jsonData, USER_PERMISSION_CACHE_EXPIRE, TimeUnit.MINUTES);
            log.debug("缓存用户权限列表成功, userId: {}, permissions count: {}", userId, permissions.size());
        } catch (Exception e) {
            log.error("缓存用户权限列表失败, userId: {}", userId, e);
        }
    }

    /**
     * 获取用户权限列表（优化版本）
     */
    @SuppressWarnings("unchecked")
    public List<String> getUserPermissions(Long userId) {
        if (userId == null) {
            return null;
        }

        try {
            String cacheKey = USER_PERMISSION_CACHE_KEY + userId + ":list";
            String cachedData = (String) redisTemplate.opsForValue().get(cacheKey);
            
            if (StringUtils.isNotBlank(cachedData)) {
                incrementCacheHitCount("user");
                return objectMapper.readValue(cachedData, new TypeReference<List<String>>() {});
            }
            
            incrementCacheMissCount("user");
            return null;
        } catch (Exception e) {
            log.error("从缓存获取用户权限列表失败, userId: {}", userId, e);
            return null;
        }
    }

    /**
     * 缓存角色权限列表（优化版本）
     */
    public void cacheRolePermissions(String roleCode, List<String> permissions) {
        if (StringUtils.isBlank(roleCode) || permissions == null) {
            return;
        }

        try {
            String cacheKey = ROLE_PERMISSION_CACHE_KEY + roleCode + ":list";
            String jsonData = objectMapper.writeValueAsString(permissions);
            redisTemplate.opsForValue().set(cacheKey, jsonData, ROLE_PERMISSION_CACHE_EXPIRE, TimeUnit.MINUTES);
            log.debug("缓存角色权限列表成功, roleCode: {}, permissions count: {}", roleCode, permissions.size());
        } catch (Exception e) {
            log.error("缓存角色权限列表失败, roleCode: {}", roleCode, e);
        }
    }

    /**
     * 获取角色权限列表（优化版本）
     */
    @SuppressWarnings("unchecked")
    public List<String> getRolePermissions(String roleCode) {
        if (StringUtils.isBlank(roleCode)) {
            return null;
        }

        try {
            String cacheKey = ROLE_PERMISSION_CACHE_KEY + roleCode + ":list";
            String cachedData = (String) redisTemplate.opsForValue().get(cacheKey);
            
            if (StringUtils.isNotBlank(cachedData)) {
                incrementCacheHitCount("role");
                return objectMapper.readValue(cachedData, new TypeReference<List<String>>() {});
            }
            
            incrementCacheMissCount("role");
            return null;
        } catch (Exception e) {
            log.error("从缓存获取角色权限列表失败, roleCode: {}", roleCode, e);
            return null;
        }
    }

    /**
     * 缓存资源权限（优化版本）
     */
    public void cacheResourcePermission(Long userId, String resourceType, Long resourceId, boolean hasPermission) {
        if (userId == null || StringUtils.isBlank(resourceType) || resourceId == null) {
            return;
        }

        try {
            String cacheKey = RESOURCE_PERMISSION_CACHE_KEY + resourceType + ":" + resourceId + ":" + userId;
            redisTemplate.opsForValue().set(cacheKey, hasPermission, RESOURCE_PERMISSION_CACHE_EXPIRE, TimeUnit.MINUTES);
            log.debug("缓存资源权限成功, userId: {}, resourceType: {}, resourceId: {}, hasPermission: {}", 
                     userId, resourceType, resourceId, hasPermission);
        } catch (Exception e) {
            log.error("缓存资源权限失败, userId: {}, resourceType: {}, resourceId: {}", 
                     userId, resourceType, resourceId, e);
        }
    }

    /**
     * 获取资源权限（优化版本）
     */
    public Boolean getResourcePermission(Long userId, String resourceType, Long resourceId) {
        if (userId == null || StringUtils.isBlank(resourceType) || resourceId == null) {
            return null;
        }

        try {
            String cacheKey = RESOURCE_PERMISSION_CACHE_KEY + resourceType + ":" + resourceId + ":" + userId;
            Boolean cachedResult = (Boolean) redisTemplate.opsForValue().get(cacheKey);
            
            if (cachedResult != null) {
                incrementCacheHitCount("resource");
                return cachedResult;
            }
            
            incrementCacheMissCount("resource");
            return null;
        } catch (Exception e) {
            log.error("从缓存获取资源权限失败, userId: {}, resourceType: {}, resourceId: {}", 
                     userId, resourceType, resourceId, e);
            return null;
        }
    }

    /**
     * 清除用户相关的所有缓存（优化版本）
     */
    public void evictUserRelatedCaches(Long userId) {
        if (userId == null) {
            return;
        }

        try {
            // 清除用户权限缓存
            clearUserPermissionCache(userId);
            
            // 清除用户权限列表缓存
            String userPermissionListKey = USER_PERMISSION_CACHE_KEY + userId + ":list";
            redisTemplate.delete(userPermissionListKey);
            
            // 清除用户相关的资源权限缓存
            String pattern = RESOURCE_PERMISSION_CACHE_KEY + "*:" + userId;
            Set<String> keys = redisKeyScanner.scanKeys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.debug("清除用户相关资源权限缓存, userId: {}, keys count: {}", userId, keys.size());
            }
        } catch (Exception e) {
            log.error("清除用户相关缓存失败, userId: {}", userId, e);
        }
    }

    /**
     * 清除角色相关的所有缓存（优化版本）
     */
    public void evictRoleRelatedCaches(String roleCode) {
        if (StringUtils.isBlank(roleCode)) {
            return;
        }

        try {
            // 清除角色权限缓存
            clearRolePermissionCache(roleCode);
            
            // 清除角色权限列表缓存
            String rolePermissionListKey = ROLE_PERMISSION_CACHE_KEY + roleCode + ":list";
            redisTemplate.delete(rolePermissionListKey);
            
            log.debug("清除角色相关缓存完成, roleCode: {}", roleCode);
        } catch (Exception e) {
            log.error("清除角色相关缓存失败, roleCode: {}", roleCode, e);
        }
    }

    /**
     * 清除资源相关的所有缓存（优化版本）
     */
    public void evictResourceRelatedCaches(String resourceType, Long resourceId) {
        if (StringUtils.isBlank(resourceType) || resourceId == null) {
            return;
        }

        try {
            String pattern = RESOURCE_PERMISSION_CACHE_KEY + resourceType + ":" + resourceId + ":*";
            Set<String> keys = redisKeyScanner.scanKeys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.debug("清除资源相关权限缓存, resourceType: {}, resourceId: {}, keys count: {}", 
                         resourceType, resourceId, keys.size());
            }
        } catch (Exception e) {
            log.error("清除资源相关缓存失败, resourceType: {}, resourceId: {}", resourceType, resourceId, e);
        }
    }

    /**
     * 安全转换Redis值为Long类型
     * 
     * @param value Redis获取的值
     * @return Long值，如果转换失败返回null
     */
    private Long convertToLong(Object value) {
        if (value == null) {
            return null;
        }
        
        try {
            if (value instanceof Long) {
                return (Long) value;
            } else if (value instanceof String) {
                String strValue = (String) value;
                return StringUtils.isNotBlank(strValue) ? Long.parseLong(strValue) : null;
            } else if (value instanceof Number) {
                return ((Number) value).longValue();
            } else {
                log.warn("无法转换为Long类型的值: {} (类型: {})", value, value.getClass().getSimpleName());
                return null;
            }
        } catch (NumberFormatException e) {
            log.warn("转换为Long失败: {}", value, e);
            return null;
        }
    }
}
