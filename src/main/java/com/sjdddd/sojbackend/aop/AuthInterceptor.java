package com.sjdddd.sojbackend.aop;

import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.annotation.PermissionCheck;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.enums.UserRoleEnum;
import com.sjdddd.sojbackend.service.PermissionLogService;
import com.sjdddd.sojbackend.service.PermissionService;
import com.sjdddd.sojbackend.service.UserService;
import lombok.extern.slf4j.Slf4j;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 权限校验 AOP
 *
 * 处理@AuthCheck注解的权限验证，保持向后兼容性
 * 集成新的权限管理系统，支持@PermissionCheck注解权限检查
 * 提供统一的操作日志记录
 */
@Aspect
@Component
@Slf4j
public class AuthInterceptor {

    @Resource
    private UserService userService;

    @Resource
    private PermissionLogService permissionLogService;

    @Resource
    private PermissionService permissionService;

    /**
     * 统一权限检查拦截器 - 处理@AuthCheck和@PermissionCheck注解
     * 保持@AuthCheck向后兼容，同时支持新的@PermissionCheck权限系统
     *
     * @param joinPoint 连接点
     * @return 方法执行结果
     * @throws Throwable 方法执行异常
     */
    @Around("@annotation(com.sjdddd.sojbackend.annotation.AuthCheck) || @annotation(com.sjdddd.sojbackend.annotation.PermissionCheck)")
    public Object doUnifiedInterceptor(ProceedingJoinPoint joinPoint) throws Throwable {
        long startTime = System.currentTimeMillis();

        // 获取当前登录用户
        User loginUser = getCurrentUser();

        // 获取方法签名
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();

        // 检查是否有@AuthCheck注解
        AuthCheck authCheck = method.getAnnotation(AuthCheck.class);

        // 检查是否有@PermissionCheck注解
        PermissionCheck permissionCheck = method.getAnnotation(PermissionCheck.class);

        try {
            String mustRole = null;
            List<String> requiredPermissions = null;

            // 处理@AuthCheck的角色要求（向后兼容）
            if (authCheck != null && StringUtils.isNotBlank(authCheck.mustRole())) {
                mustRole = authCheck.mustRole();
                checkRolePermission(loginUser, mustRole);
            }

            // 处理@PermissionCheck的权限要求
            if (permissionCheck != null) {
                // 检查角色权限（向后兼容@AuthCheck的mustRole功能）
                if (StringUtils.isNotBlank(permissionCheck.mustRole())) {
                    // 如果同时存在@AuthCheck和@PermissionCheck的mustRole，使用@PermissionCheck的
                    mustRole = permissionCheck.mustRole();
                    checkRolePermission(loginUser, mustRole);
                }

                // 检查模块操作权限（新的权限系统）
                if (permissionCheck.permissions().length > 0) {
                    requiredPermissions = Arrays.asList(permissionCheck.permissions());
                    checkActionPermissions(loginUser.getId(), permissionCheck);
                }
            }

            // 通过权限验证，执行原方法
            Object result = joinPoint.proceed();

            // 记录成功的权限检查日志
            recordPermissionLog(joinPoint, loginUser, mustRole, requiredPermissions, true, null, startTime);

            return result;

        } catch (BusinessException e) {
            // 记录失败的权限检查日志
            String logRole = authCheck != null ? authCheck.mustRole() :
                            (permissionCheck != null ? permissionCheck.mustRole() : null);
            List<String> logPermissions = permissionCheck != null && permissionCheck.permissions().length > 0 ?
                                        Arrays.asList(permissionCheck.permissions()) : null;
            recordPermissionLog(joinPoint, loginUser, logRole, logPermissions, false, e.getMessage(), startTime);
            throw e;
        } catch (Exception e) {
            // 记录系统异常日志
            String logRole = authCheck != null ? authCheck.mustRole() :
                            (permissionCheck != null ? permissionCheck.mustRole() : null);
            List<String> logPermissions = permissionCheck != null && permissionCheck.permissions().length > 0 ?
                                        Arrays.asList(permissionCheck.permissions()) : null;
            recordPermissionLog(joinPoint, loginUser, logRole, logPermissions, false, "系统异常: " + e.getMessage(), startTime);
            throw e;
        }
    }

    /**
     * 获取当前登录用户
     */
    private User getCurrentUser() {
        RequestAttributes requestAttributes = RequestContextHolder.currentRequestAttributes();
        HttpServletRequest request = ((ServletRequestAttributes) requestAttributes).getRequest();
        User loginUser = userService.getLoginUser(request);

        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        return loginUser;
    }

    /**
     * 检查操作权限
     */
    private void checkActionPermissions(Long userId, PermissionCheck permissionCheck) {
        List<String> actionCodes = Arrays.asList(permissionCheck.permissions());
        boolean hasPermission;

        if (permissionCheck.logic() == PermissionCheck.LogicType.OR) {
            // OR逻辑：只需要满足任一权限
            hasPermission = permissionService.hasAnyPermission(userId, actionCodes);
        } else {
            // AND逻辑：需要满足所有权限
            hasPermission = permissionService.hasPermissions(userId, actionCodes);
        }

        if (!hasPermission) {
            log.warn("用户{}的操作权限检查失败，所需权限: {}, 逻辑类型: {}",
                userId, actionCodes, permissionCheck.logic());
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, permissionCheck.message());
        }
    }

    /**
     * 检查角色权限（兼容旧版@AuthCheck逻辑）
     */
    private void checkRolePermission(User loginUser, String mustRole) {
        UserRoleEnum mustUserRoleEnum = UserRoleEnum.getEnumByValue(mustRole);
        if (mustUserRoleEnum == null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无效的角色要求");
        }

        String userRole = loginUser.getUserRole();
        UserRoleEnum currentUserRole = UserRoleEnum.getEnumByValue(userRole);

        // 如果被封号，直接拒绝
        if (currentUserRole == UserRoleEnum.BAN) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "用户已被封号");
        }

        // 使用新的角色级别比较逻辑，支持super_admin角色
        if (currentUserRole == null || !currentUserRole.isHigherOrEqualThan(mustUserRoleEnum)) {
            log.warn("用户{}角色权限不足，当前角色: {}, 需要角色: {}",
                loginUser.getId(), userRole, mustRole);
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "角色权限不足");
        }
    }

    /**
     * 记录权限检查日志
     */
    private void recordPermissionLog(ProceedingJoinPoint joinPoint, User loginUser,
                                   String mustRole, List<String> requiredPermissions,
                                   boolean success, String errorMessage, long startTime) {
        try {
            String methodName = joinPoint.getSignature().getDeclaringTypeName() + "." + joinPoint.getSignature().getName();
            long duration = System.currentTimeMillis() - startTime;

            // 构建操作详情
            Map<String, Object> operationDetailMap = new HashMap<>();
            operationDetailMap.put("method", methodName);
            operationDetailMap.put("requiredRole", StringUtils.isNotBlank(mustRole) ? mustRole : "无");
            operationDetailMap.put("requiredPermissions", requiredPermissions != null ? requiredPermissions : "无");
            operationDetailMap.put("executionTime", duration + "ms");
            operationDetailMap.put("userRole", loginUser.getUserRole());
            operationDetailMap.put("userId", loginUser.getId());
            operationDetailMap.put("checkType", requiredPermissions != null ? "Permission+Role" : "Role");

            // 异步记录权限操作日志
            String clientIp = "未知IP";
            String userAgent = "未知客户端";
            try {
                RequestAttributes requestAttributes = RequestContextHolder.currentRequestAttributes();
                HttpServletRequest request = ((ServletRequestAttributes) requestAttributes).getRequest();
                clientIp = request.getRemoteAddr();
                userAgent = request.getHeader("User-Agent");
            } catch (Exception e) {
                log.debug("获取请求信息失败", e);
            }

            permissionLogService.recordOperationLogAsync(
                loginUser.getId(),
                loginUser.getUserName(),
                requiredPermissions != null ? "PERMISSION_CHECK" : "ROLE_CHECK",
                "USER", // targetType
                loginUser.getId(), // targetId
                loginUser.getUserName(), // targetName
                operationDetailMap,
                success,
                errorMessage,
                clientIp,
                userAgent
            );

        } catch (Exception e) {
            // 日志记录失败不应影响业务流程
            log.error("记录权限检查日志失败", e);
        }
    }
}

