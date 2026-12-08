package com.sjdddd.sojbackend.aop;

import com.sjdddd.sojbackend.annotation.PermissionCheck;
import com.sjdddd.sojbackend.annotation.ResourcePermission;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.service.PermissionLogService;
import com.sjdddd.sojbackend.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.ObjectMapper;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * 权限操作日志切面
 * 自动记录权限相关操作的审计日志，通过独立的 Spring Bean 异步落库（避免 @Async 自调用失效）
 */
@Aspect
@Component
@Slf4j
public class PermissionLogAspect {

    @Resource
    private PermissionLogService permissionLogService;

    @Resource
    private UserService userService;

    @Resource
    private ObjectMapper objectMapper;

    @Around("@annotation(permissionCheck)")
    public Object logPermissionCheck(ProceedingJoinPoint joinPoint, PermissionCheck permissionCheck) throws Throwable {
        return logPermissionOperation(joinPoint, "PERMISSION_CHECK", createPermissionCheckDetail(permissionCheck));
    }

    @Around("@annotation(resourcePermission)")
    public Object logResourcePermission(ProceedingJoinPoint joinPoint, ResourcePermission resourcePermission) throws Throwable {
        return logPermissionOperation(joinPoint, "RESOURCE_PERMISSION", createResourcePermissionDetail(resourcePermission));
    }

    @Around("execution(* com.sjdddd.sojbackend.controller.PermissionManagementController.*(..))")
    public Object logPermissionManagement(ProceedingJoinPoint joinPoint) throws Throwable {
        return logPermissionOperation(joinPoint, "PERMISSION_MANAGEMENT", null);
    }

    private Object logPermissionOperation(ProceedingJoinPoint joinPoint, String operationType, String additionalDetail) throws Throwable {
        long startTime = System.currentTimeMillis();
        String methodName = joinPoint.getSignature().getDeclaringTypeName() + "." + joinPoint.getSignature().getName();

        // 在请求线程上提前捕获用户与 HTTP 上下文，避免异步线程中 RequestContextHolder 为空
        User currentUser = getCurrentUser();
        Long userId = currentUser != null ? currentUser.getId() : null;
        String userName = currentUser != null ? currentUser.getUserName() : "系统用户";
        String clientIp = getCurrentClientIp();
        String userAgent = getCurrentUserAgent();
        String requestInfo = getRequestInfo();

        try {
            Object result = joinPoint.proceed();
            dispatchAsyncLog(userId, userName, operationType, methodName,
                    true, null, additionalDetail, requestInfo, clientIp, userAgent, startTime);
            return result;
        } catch (Exception e) {
            dispatchAsyncLog(userId, userName, operationType, methodName,
                    false, e.getMessage(), additionalDetail, requestInfo, clientIp, userAgent, startTime);
            throw e;
        }
    }

    /**
     * 委托给 Spring 管理的异步 Bean (PermissionLogService#recordOperationLogAsync) 执行异步写库
     */
    private void dispatchAsyncLog(Long userId, String userName, String operationType, String methodName,
                                  boolean success, String errorMessage,
                                  String additionalDetail, String requestInfo,
                                  String clientIp, String userAgent, long startTime) {
        try {
            long duration = System.currentTimeMillis() - startTime;

            Map<String, Object> operationDetail = new HashMap<>();
            operationDetail.put("method", methodName);
            operationDetail.put("duration", duration + "ms");
            operationDetail.put("requestInfo", requestInfo);

            if (additionalDetail != null) {
                operationDetail.put("additionalInfo", additionalDetail);
            }

            permissionLogService.recordOperationLogAsync(
                    userId,
                    userName,
                    operationType,
                    "PERMISSION",
                    userId,
                    userName,
                    operationDetail,
                    success,
                    errorMessage,
                    clientIp,
                    userAgent
            );
        } catch (Exception e) {
            log.error("异步记录权限操作日志失败", e);
        }
    }

    private String createPermissionCheckDetail(PermissionCheck permissionCheck) {
        Map<String, Object> detail = new HashMap<>();
        detail.put("requiredPermissions", Arrays.asList(permissionCheck.permissions()));
        detail.put("logicType", permissionCheck.logic().name());
        detail.put("mustRole", permissionCheck.mustRole());
        detail.put("allowOwner", permissionCheck.allowOwner());

        try {
            return objectMapper.writeValueAsString(detail);
        } catch (Exception e) {
            log.warn("创建权限检查详情JSON失败", e);
            return detail.toString();
        }
    }

    private String createResourcePermissionDetail(ResourcePermission resourcePermission) {
        Map<String, Object> detail = new HashMap<>();
        detail.put("resourceType", resourcePermission.resourceType());
        detail.put("action", resourcePermission.action());
        detail.put("resourceIdParam", resourcePermission.resourceIdParam());
        detail.put("allowOwner", resourcePermission.allowOwner());
        detail.put("ownerIdParam", resourcePermission.ownerIdParam());

        try {
            return objectMapper.writeValueAsString(detail);
        } catch (Exception e) {
            log.warn("创建资源权限检查详情JSON失败", e);
            return detail.toString();
        }
    }

    private User getCurrentUser() {
        try {
            RequestAttributes requestAttributes = RequestContextHolder.currentRequestAttributes();
            HttpServletRequest request = ((ServletRequestAttributes) requestAttributes).getRequest();
            return userService.getLoginUserPermitNull(request);
        } catch (Exception e) {
            log.debug("获取当前用户失败", e);
            return null;
        }
    }

    private String getRequestInfo() {
        try {
            RequestAttributes requestAttributes = RequestContextHolder.currentRequestAttributes();
            HttpServletRequest request = ((ServletRequestAttributes) requestAttributes).getRequest();

            Map<String, Object> requestDetail = new HashMap<>();
            requestDetail.put("method", request.getMethod());
            requestDetail.put("uri", request.getRequestURI());
            requestDetail.put("remoteAddr", getClientIpAddress(request));
            requestDetail.put("userAgent", request.getHeader("User-Agent"));

            return objectMapper.writeValueAsString(requestDetail);
        } catch (Exception e) {
            log.debug("获取请求信息失败", e);
            return null;
        }
    }

    private String getClientIpAddress(HttpServletRequest request) {
        String[] headers = {"X-Forwarded-For", "Proxy-Client-IP", "WL-Proxy-Client-IP",
                "HTTP_CLIENT_IP", "HTTP_X_FORWARDED_FOR"};

        for (String header : headers) {
            String ip = request.getHeader(header);
            if (ip != null && !ip.isEmpty() && !"unknown".equalsIgnoreCase(ip)) {
                return ip.split(",")[0].trim();
            }
        }

        return request.getRemoteAddr();
    }

    private String getCurrentClientIp() {
        try {
            RequestAttributes requestAttributes = RequestContextHolder.currentRequestAttributes();
            HttpServletRequest request = ((ServletRequestAttributes) requestAttributes).getRequest();
            return getClientIpAddress(request);
        } catch (Exception e) {
            log.debug("获取客户端IP失败", e);
            return "未知IP";
        }
    }

    private String getCurrentUserAgent() {
        try {
            RequestAttributes requestAttributes = RequestContextHolder.currentRequestAttributes();
            HttpServletRequest request = ((ServletRequestAttributes) requestAttributes).getRequest();
            return request.getHeader("User-Agent");
        } catch (Exception e) {
            log.debug("获取用户代理失败", e);
            return "未知客户端";
        }
    }
}
