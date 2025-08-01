package com.sjdddd.sojbackend.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.model.dto.permission.*;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.vo.permission.*;
import com.sjdddd.sojbackend.service.PermissionService;
import com.sjdddd.sojbackend.service.PermissionLogService;
import com.sjdddd.sojbackend.service.RoleService;
import com.sjdddd.sojbackend.service.UserService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 权限管理控制器
 *
 * @author sjdddd
 */
@Api(tags = "权限管理接口")
@RestController
@RequestMapping("/permission")
@Slf4j
public class PermissionManagementController {

    @Resource
    private PermissionService permissionService;

    @Resource
    private UserService userService;

    @Resource
    private RoleService roleService;

    @Resource
    private PermissionLogService permissionLogService;

    @ApiOperation(value = "权限缓存预热")
    @PostMapping("/cache/warmup")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<String> warmUpCache() {
        try {
            permissionService.warmUpPermissionCache();
            return ResultUtils.success("权限缓存预热成功");
        } catch (Exception e) {
            log.error("权限缓存预热失败", e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "权限缓存预热失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "获取权限缓存统计信息")
    @GetMapping("/cache/stats")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Map<String, Object>> getCacheStats() {
        try {
            Map<String, Object> stats = permissionService.getPermissionCacheStats();
            return ResultUtils.success(stats);
        } catch (Exception e) {
            log.error("获取权限缓存统计失败", e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "获取权限缓存统计失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "获取用户权限信息")
    @GetMapping("/user/{userId}")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<UserPermissionVO> getUserPermissions(
            @ApiParam(value = "用户ID", required = true) @PathVariable Long userId) {

        if (userId == null || userId <= 0) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "用户ID不能为空且必须大于0");
        }

        try {
            UserPermissionVO userPermissionVO = permissionService.getUserPermissions(userId);
            if (userPermissionVO == null) {
                return ResultUtils.error(ErrorCode.NOT_FOUND_ERROR, "用户不存在或无权限信息");
            }
            return ResultUtils.success(userPermissionVO);
        } catch (Exception e) {
            log.error("获取用户权限信息失败, userId: {}", userId, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "获取用户权限信息失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "修改用户角色")
    @PutMapping("/user/{userId}/role")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<String> updateUserRole(
            @ApiParam(value = "用户ID", required = true) @PathVariable Long userId,
            @RequestBody UserRoleUpdateRequest request,
            HttpServletRequest httpRequest) {

        // 参数验证
        if (userId == null || userId <= 0) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "用户ID不能为空且必须大于0");
        }

        if (request == null || request.getRoleCode() == null || request.getRoleCode().trim().isEmpty()) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "角色代码不能为空");
        }

        try {
            // 获取当前登录用户作为操作人
            User loginUser = userService.getLoginUser(httpRequest);
            Long operatorId = loginUser.getId();

            // 调用服务层方法修改用户角色
            boolean success = permissionService.changeUserRole(
                userId,
                request.getRoleCode().trim(),
                operatorId,
                request.getReason()
            );

            if (success) {
                log.info("用户角色修改成功, userId: {}, newRole: {}, operator: {}",
                    userId, request.getRoleCode(), operatorId);
                return ResultUtils.success("用户角色修改成功");
            } else {
                return ResultUtils.error(ErrorCode.OPERATION_ERROR, "用户角色修改失败");
            }

        } catch (Exception e) {
            log.error("修改用户角色失败, userId: {}, roleCode: {}", userId, request.getRoleCode(), e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "修改用户角色失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "获取用户权限列表")
    @GetMapping("/user/list")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Map<String, Object>> getUserPermissionList(UserPermissionListRequest request) {

        // 参数验证和默认值设置
        long current = request.getCurrent() > 0 ? request.getCurrent() : 1L;
        long pageSize = request.getPageSize() > 0 ? request.getPageSize() : 10L;

        // 分页大小限制
        if (pageSize > 50) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "分页大小不能超过50");
        }

        try {
            Map<String, Object> result = permissionService.getUserPermissionList(
                request.getRoleCode(),
                request.getUserName(),
                request.getUserAccount(),
                request.getSortField(),
                request.getSortOrder(),
                current,
                pageSize
            );

            return ResultUtils.success(result);

        } catch (Exception e) {
            log.error("获取用户权限列表失败, request: {}", request, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "获取用户权限列表失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "批量修改用户角色")
    @PostMapping("/user/batch-role")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<String> batchUpdateUserRoles(
            @RequestBody BatchRoleUpdateRequest request,
            HttpServletRequest httpRequest) {

        // 参数验证
        if (request == null) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "请求参数不能为空");
        }

        if (request.getUserIds() == null || request.getUserIds().isEmpty()) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "用户ID列表不能为空");
        }

        if (request.getUserIds().size() > 1000) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "批量操作用户数量不能超过1000");
        }

        if (request.getTargetRoleCode() == null || request.getTargetRoleCode().trim().isEmpty()) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "目标角色代码不能为空");
        }

        try {
            // 获取当前登录用户作为操作人
            User loginUser = userService.getLoginUser(httpRequest);
            Long operatorId = loginUser.getId();

            // 调用服务层方法批量修改用户角色
            String taskId = permissionService.batchUpdateUserRoles(
                request.getUserIds(),
                request.getTargetRoleCode().trim(),
                operatorId,
                request.getReason()
            );

            log.info("批量用户角色修改任务已创建, taskId: {}, userCount: {}, targetRole: {}, operator: {}",
                taskId, request.getUserIds().size(), request.getTargetRoleCode(), operatorId);

            return ResultUtils.success("批量角色修改任务已创建，任务ID: " + taskId);

        } catch (Exception e) {
            log.error("批量修改用户角色失败, request: {}", request, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "批量修改用户角色失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "检查用户权限")
    @PostMapping("/check")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<PermissionCheckResultVO> checkUserPermission(
            @RequestBody PermissionCheckRequest request) {

        // 参数验证
        if (request == null) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "请求参数不能为空");
        }

        if (request.getUserId() == null || request.getUserId() <= 0) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "用户ID不能为空且必须大于0");
        }

        if (request.getAction() == null || request.getAction().trim().isEmpty()) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "权限操作代码不能为空");
        }

        try {
            // 创建权限检查结果对象
            PermissionCheckResultVO result = new PermissionCheckResultVO();
            boolean hasPermission = false;
            String reason = "";

            // 获取用户信息来获取角色
            User user = userService.getById(request.getUserId());
            if (user == null) {
                return ResultUtils.error(ErrorCode.NOT_FOUND_ERROR, "用户不存在");
            }

            // 设置用户角色信息
            String userRole = user.getUserRole();
            result.setUserRole(userRole);
            result.setRequiredPermission(request.getAction().trim());

            // 根据是否有资源信息进行不同的权限检查
            if (request.getResourceType() != null && request.getResourceId() != null) {
                // 资源级权限检查
                hasPermission = permissionService.hasResourcePermission(
                    request.getUserId(),
                    request.getResourceType(),
                    request.getResourceId(),
                    request.getAction().trim()
                );

                if (hasPermission) {
                    reason = String.format("用户具有资源 %s(%d) 的 %s 权限",
                        request.getResourceType(), request.getResourceId(), request.getAction());
                } else {
                    reason = String.format("用户缺少资源 %s(%d) 的 %s 权限",
                        request.getResourceType(), request.getResourceId(), request.getAction());
                }
            } else {
                // 模块级权限检查
                hasPermission = permissionService.hasPermission(
                    request.getUserId(),
                    request.getAction().trim()
                );

                if (hasPermission) {
                    reason = String.format("用户具有 %s 权限", request.getAction());
                } else {
                    reason = String.format("用户缺少 %s 权限", request.getAction());
                }
            }

            // 设置检查结果
            result.setHasPermission(hasPermission);
            result.setReason(reason);

            // 设置角色级别（如果能获取到）
            if (userRole != null) {
                // 根据角色设置角色级别
                switch (userRole.toLowerCase()) {
                    case "super_admin":
                        result.setRoleLevel(4);
                        break;
                    case "admin":
                        result.setRoleLevel(3);
                        break;
                    case "user":
                        result.setRoleLevel(2);
                        break;
                    case "ban":
                        result.setRoleLevel(1);
                        break;
                    default:
                        result.setRoleLevel(0);
                }
            }

            log.info("权限检查完成, userId: {}, action: {}, hasPermission: {}, reason: {}",
                request.getUserId(), request.getAction(), hasPermission, reason);

            return ResultUtils.success(result);

        } catch (Exception e) {
            log.error("检查用户权限失败, request: {}", request, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "检查用户权限失败: " + e.getMessage());
        }
    }

    // ====================== 角色管理接口 (Section 8.2) ======================

    @ApiOperation(value = "获取角色列表")
    @GetMapping("/role/list")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<List<RoleManagementVO>> getRoleList() {
        try {
            List<RoleManagementVO> roles = roleService.getAllRoles();
            return ResultUtils.success(roles);
        } catch (Exception e) {
            log.error("获取角色列表失败", e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "获取角色列表失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "创建角色")
    @PostMapping("/role")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Long> createRole(@RequestBody RoleAddRequest request, HttpServletRequest httpRequest) {
        // 参数验证
        if (request == null) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "请求参数不能为空");
        }

        if (request.getRoleName() == null || request.getRoleName().trim().isEmpty()) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "角色名称不能为空");
        }

        if (request.getRoleCode() == null || request.getRoleCode().trim().isEmpty()) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "角色代码不能为空");
        }

        if (request.getRoleLevel() == null || request.getRoleLevel() < 1 || request.getRoleLevel() > 10) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "角色级别必须在1-10之间");
        }

        try {
            // 获取当前登录用户作为操作人
            User loginUser = userService.getLoginUser(httpRequest);
            Long operatorId = loginUser.getId();

            // 创建角色
            Long roleId = roleService.createRole(
                request.getRoleName().trim(),
                request.getRoleCode().trim(),
                request.getRoleLevel(),
                request.getDescription(),
                operatorId
            );

            log.info("创建角色成功, roleId: {}, roleCode: {}, operator: {}",
                roleId, request.getRoleCode(), operatorId);

            return ResultUtils.success(roleId);

        } catch (Exception e) {
            log.error("创建角色失败, request: {}", request, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "创建角色失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "修改角色")
    @PutMapping("/role/{roleId}")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<String> updateRole(
            @ApiParam(value = "角色ID", required = true) @PathVariable Long roleId,
            @RequestBody RoleUpdateRequest request,
            HttpServletRequest httpRequest) {

        // 参数验证
        if (roleId == null || roleId <= 0) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "角色ID不能为空且必须大于0");
        }

        if (request == null) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "请求参数不能为空");
        }

        if (request.getRoleName() == null || request.getRoleName().trim().isEmpty()) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "角色名称不能为空");
        }

        try {
            // 获取当前登录用户作为操作人
            User loginUser = userService.getLoginUser(httpRequest);
            Long operatorId = loginUser.getId();

            // 更新角色
            boolean success = roleService.updateRole(
                roleId,
                request.getRoleName().trim(),
                request.getDescription(),
                operatorId
            );

            if (success) {
                log.info("修改角色成功, roleId: {}, operator: {}", roleId, operatorId);
                return ResultUtils.success("角色修改成功");
            } else {
                return ResultUtils.error(ErrorCode.OPERATION_ERROR, "角色修改失败");
            }

        } catch (Exception e) {
            log.error("修改角色失败, roleId: {}, request: {}", roleId, request, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "修改角色失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "删除角色")
    @DeleteMapping("/role/{roleId}")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<String> deleteRole(
            @ApiParam(value = "角色ID", required = true) @PathVariable Long roleId,
            HttpServletRequest httpRequest) {

        // 参数验证
        if (roleId == null || roleId <= 0) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "角色ID不能为空且必须大于0");
        }

        try {
            // 获取当前登录用户作为操作人
            User loginUser = userService.getLoginUser(httpRequest);
            Long operatorId = loginUser.getId();

            // 删除角色
            boolean success = roleService.deleteRole(roleId, operatorId);

            if (success) {
                log.info("删除角色成功, roleId: {}, operator: {}", roleId, operatorId);
                return ResultUtils.success("角色删除成功");
            } else {
                return ResultUtils.error(ErrorCode.OPERATION_ERROR, "角色删除失败");
            }

        } catch (Exception e) {
            log.error("删除角色失败, roleId: {}", roleId, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "删除角色失败: " + e.getMessage());
        }
    }

    // ====================== 权限配置接口 (Section 8.3) ======================

    @ApiOperation(value = "获取权限模块列表")
    @GetMapping("/module/list")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<List<PermissionModuleVO>> getModuleList() {
        try {
            List<PermissionModuleVO> modules = permissionService.getPermissionModules();
            return ResultUtils.success(modules);
        } catch (Exception e) {
            log.error("获取权限模块列表失败", e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "获取权限模块列表失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "获取权限操作列表")
    @GetMapping("/action/list")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<List<PermissionActionVO>> getActionList(@RequestParam(required = false) String moduleCode) {
        try {
            List<PermissionActionVO> actions = permissionService.getPermissionActions(moduleCode);
            return ResultUtils.success(actions);
        } catch (Exception e) {
            log.error("获取权限操作列表失败", e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "获取权限操作列表失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "配置角色权限")
    @PostMapping("/role/{roleId}/actions")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<String> configureRolePermissions(
            @ApiParam(value = "角色ID", required = true) @PathVariable Long roleId,
            @RequestBody RolePermissionConfigRequest request,
            HttpServletRequest httpRequest) {

        // 参数验证
        if (roleId == null || roleId <= 0) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "角色ID不能为空且必须大于0");
        }

        if (request == null) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "请求参数不能为空");
        }

        if (request.getActionIds() == null) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "权限操作ID列表不能为null");
        }

        try {
            // 获取当前登录用户作为操作人
            User loginUser = userService.getLoginUser(httpRequest);
            Long operatorId = loginUser.getId();

            // 配置角色权限
            boolean success = roleService.configureRolePermissions(roleId, request.getActionIds(), operatorId);

            if (success) {
                log.info("配置角色权限成功, roleId: {}, actionCount: {}, operator: {}",
                    roleId, request.getActionIds().size(), operatorId);
                return ResultUtils.success("角色权限配置成功");
            } else {
                return ResultUtils.error(ErrorCode.OPERATION_ERROR, "角色权限配置失败");
            }

        } catch (Exception e) {
            log.error("配置角色权限失败, roleId: {}, request: {}", roleId, request, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "配置角色权限失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "获取指定角色的权限操作列表")
    @GetMapping("/role/{roleId}/actions")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<List<PermissionActionVO>> getRoleActions(
            @ApiParam(value = "角色ID", required = true) @PathVariable Long roleId) {

        // 参数验证
        if (roleId == null || roleId <= 0) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "角色ID不能为空且必须大于0");
        }

        try {
            // 调用服务层获取角色权限操作列表
            List<PermissionActionVO> actions = roleService.getRoleActions(roleId);
            
            log.info("成功获取角色权限操作列表, roleId: {}, actionCount: {}", roleId, actions.size());
            return ResultUtils.success(actions);

        } catch (Exception e) {
            log.error("获取角色权限操作列表失败, roleId: {}", roleId, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "获取角色权限操作列表失败: " + e.getMessage());
        }
    }

    // ====================== 操作日志接口 (Section 8.4) ======================

    @ApiOperation(value = "获取操作日志列表")
    @GetMapping("/log/list")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Map<String, Object>> getOperationLogList(PermissionOperationLogQueryRequest request) {

        // 参数验证和默认值设置
        if (request == null) {
            request = new PermissionOperationLogQueryRequest();
        }

        long current = request.getCurrent() > 0 ? request.getCurrent() : 1L;
        long pageSize = request.getPageSize() > 0 ? request.getPageSize() : 10L;

        // 分页大小限制
        if (pageSize > 100) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "分页大小不能超过100");
        }

        request.setCurrent(current);
        request.setPageSize(pageSize);

        try {
            // 调用服务层获取操作日志分页数据
            IPage<PermissionOperationLogVO> logPage = permissionLogService.getOperationLogPage(request);
            
            // 构建返回结果
            Map<String, Object> result = new HashMap<>();
            result.put("records", logPage.getRecords());
            result.put("total", logPage.getTotal());
            result.put("current", logPage.getCurrent());
            result.put("pages", logPage.getPages());
            result.put("size", logPage.getSize());

            log.info("获取操作日志列表成功, 总数: {}, 当前页: {}", logPage.getTotal(), current);
            return ResultUtils.success(result);

        } catch (Exception e) {
            log.error("获取操作日志列表失败, request: {}", request, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "获取操作日志列表失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "导出操作日志")
    @GetMapping("/log/export")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<String> exportOperationLogs(
            PermissionOperationLogQueryRequest request,
            @RequestParam(defaultValue = "excel") String format) {

        // 参数验证
        if (request == null) {
            request = new PermissionOperationLogQueryRequest();
        }

        if (!"excel".equalsIgnoreCase(format) && !"csv".equalsIgnoreCase(format)) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "导出格式只支持excel或csv");
        }

        try {
            // 导出操作日志
            String result = permissionLogService.exportOperationLogs(request, format);

            log.info("导出操作日志成功, format: {}, result: {}", format, result);
            return ResultUtils.success(result);

        } catch (Exception e) {
            log.error("导出操作日志失败, request: {}, format: {}", request, format, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "导出操作日志失败: " + e.getMessage());
        }
    }

    // ====================== 缓存管理接口 ======================

    @ApiOperation(value = "清理指定类型权限缓存")
    @PostMapping("/cache/clear/{type}")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<String> clearPermissionCache(
            @ApiParam(value = "缓存类型", required = true, allowableValues = "user,role,resource,all") 
            @PathVariable String type) {
        
        // 参数验证
        if (StringUtils.isBlank(type)) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "缓存类型不能为空");
        }

        // 检查缓存类型是否合法
        List<String> validTypes = Arrays.asList("user", "role", "resource", "all");
        if (!validTypes.contains(type.toLowerCase())) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, 
                "缓存类型不合法，支持的类型: " + String.join(", ", validTypes));
        }

        try {
            boolean success = permissionService.clearPermissionCache(type.toLowerCase());
            if (success) {
                String message = String.format("成功清理%s权限缓存", getCacheTypeName(type));
                log.info("管理员清理权限缓存成功, type: {}", type);
                return ResultUtils.success(message);
            } else {
                return ResultUtils.error(ErrorCode.OPERATION_ERROR, "清理权限缓存失败");
            }
        } catch (Exception e) {
            log.error("清理权限缓存失败, type: {}", type, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "清理权限缓存失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "获取单个缓存详情")
    @GetMapping("/cache/detail")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Map<String, Object>> getCacheDetail(
            @ApiParam(value = "缓存键", required = true) @RequestParam String cacheKey) {
        
        // 参数验证
        if (StringUtils.isBlank(cacheKey)) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "缓存键不能为空");
        }

        try {
            Map<String, Object> detail = permissionService.getCacheDetail(cacheKey);
            log.debug("获取缓存详情成功, cacheKey: {}", cacheKey);
            return ResultUtils.success(detail);
        } catch (Exception e) {
            log.error("获取缓存详情失败, cacheKey: {}", cacheKey, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "获取缓存详情失败: " + e.getMessage());
        }
    }

    @ApiOperation(value = "清理单个缓存")
    @DeleteMapping("/cache/single")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<String> clearSingleCache(
            @ApiParam(value = "缓存键", required = true) @RequestParam String cacheKey) {
        
        // 参数验证
        if (StringUtils.isBlank(cacheKey)) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "缓存键不能为空");
        }

        try {
            boolean success = permissionService.clearSingleCache(cacheKey);
            if (success) {
                String message = String.format("成功清理缓存: %s", cacheKey);
                log.info("管理员清理单个缓存成功, cacheKey: {}", cacheKey);
                return ResultUtils.success(message);
            } else {
                return ResultUtils.error(ErrorCode.NOT_FOUND_ERROR, "缓存不存在或已过期");
            }
        } catch (Exception e) {
            log.error("清理单个缓存失败, cacheKey: {}", cacheKey, e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "清理单个缓存失败: " + e.getMessage());
        }
    }

    /**
     * 获取缓存类型的中文名称
     */
    private String getCacheTypeName(String type) {
        switch (type.toLowerCase()) {
            case "user":
                return "用户";
            case "role":
                return "角色";
            case "resource":
                return "资源";
            case "all":
                return "全部";
            default:
                return type;
        }
    }
}
