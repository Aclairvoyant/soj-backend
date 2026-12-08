package com.sjdddd.sojbackend.aop;

import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.enums.UserRoleEnum;
import com.sjdddd.sojbackend.service.PermissionLogService;
import com.sjdddd.sojbackend.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.HashMap;
import java.util.Map;

/**
 * 角色权限校验 AOP
 * 仅拦截 @AuthCheck 注解（@PermissionCheck 由 PermissionAspect 单独拦截，避免重复校验与重复日志）
 */
@Aspect
@Component
@Slf4j
public class AuthInterceptor {

    @Resource
    private UserService userService;

    @Resource
    private PermissionLogService permissionLogService;

    /**
     * 角色权限检查拦截器 - 仅处理 @AuthCheck 注解
     */
    @Around("@annotation(authCheck)")
    public Object doAuthCheckInterceptor(ProceedingJoinPoint joinPoint, AuthCheck authCheck) throws Throwable {
        long startTime = System.currentTimeMillis();
        User loginUser = getCurrentUser();
        String mustRole = authCheck.mustRole();

        try {
            if (StringUtils.isNotBlank(mustRole)) {
                checkRolePermission(loginUser, mustRole);
            }

            Object result = joinPoint.proceed();
            recordRoleCheckLog(joinPoint, loginUser, mustRole, true, null, startTime);
            return result;
        } catch (BusinessException e) {
            recordRoleCheckLog(joinPoint, loginUser, mustRole, false, e.getMessage(), startTime);
            throw e;
        } catch (Exception e) {
            recordRoleCheckLog(joinPoint, loginUser, mustRole, false, "系统异常: " + e.getMessage(), startTime);
            throw e;
        }
    }

    private User getCurrentUser() {
        RequestAttributes requestAttributes = RequestContextHolder.currentRequestAttributes();
        HttpServletRequest request = ((ServletRequestAttributes) requestAttributes).getRequest();
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }
        return loginUser;
    }

    private void checkRolePermission(User loginUser, String mustRole) {
        UserRoleEnum mustUserRoleEnum = UserRoleEnum.getEnumByValue(mustRole);
        if (mustUserRoleEnum == null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无效的角色要求");
        }

        String userRole = loginUser.getUserRole();
        UserRoleEnum currentUserRole = UserRoleEnum.getEnumByValue(userRole);

        if (currentUserRole == UserRoleEnum.BAN) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "用户已被封号");
        }

        if (currentUserRole == null || !currentUserRole.isHigherOrEqualThan(mustUserRoleEnum)) {
            log.warn("用户{}角色权限不足，当前角色: {}, 需要角色: {}",
                    loginUser.getId(), userRole, mustRole);
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "角色权限不足");
        }
    }

    private void recordRoleCheckLog(ProceedingJoinPoint joinPoint, User loginUser,
                                    String mustRole, boolean success, String errorMessage, long startTime) {
        try {
            String methodName = joinPoint.getSignature().getDeclaringTypeName() + "." + joinPoint.getSignature().getName();
            long duration = System.currentTimeMillis() - startTime;

            Map<String, Object> operationDetailMap = new HashMap<>();
            operationDetailMap.put("method", methodName);
            operationDetailMap.put("requiredRole", StringUtils.isNotBlank(mustRole) ? mustRole : "无");
            operationDetailMap.put("executionTime", duration + "ms");
            operationDetailMap.put("userRole", loginUser.getUserRole());
            operationDetailMap.put("userId", loginUser.getId());
            operationDetailMap.put("checkType", "Role");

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
                    "ROLE_CHECK",
                    "USER",
                    loginUser.getId(),
                    loginUser.getUserName(),
                    operationDetailMap,
                    success,
                    errorMessage,
                    clientIp,
                    userAgent
            );
        } catch (Exception e) {
            log.error("记录角色权限检查日志失败", e);
        }
    }
}
