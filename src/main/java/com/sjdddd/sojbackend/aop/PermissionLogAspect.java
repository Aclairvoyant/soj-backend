package com.sjdddd.sojbackend.aop;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sjdddd.sojbackend.annotation.PermissionCheck;
import com.sjdddd.sojbackend.annotation.ResourcePermission;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.service.PermissionLogService;
import com.sjdddd.sojbackend.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 权限操作日志切面
 *
 * 自动记录所有权限相关操作的审计日志
 * 支持敏感信息脱敏和异步日志记录
 *
 * @author sjdddd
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

    // 敏感信息脱敏模式
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("(password|pwd|pass).*", Pattern.CASE_INSENSITIVE);
    private static final Pattern TOKEN_PATTERN = Pattern.compile("(token|auth|secret|key).*", Pattern.CASE_INSENSITIVE);
    private static final String MASK_VALUE = "***";

    /**
     * 记录@PermissionCheck注解的权限检查操作
     */
    @Around("@annotation(permissionCheck)")
    public Object logPermissionCheck(ProceedingJoinPoint joinPoint, PermissionCheck permissionCheck) throws Throwable {
        return logPermissionOperation(joinPoint, "PERMISSION_CHECK", createPermissionCheckDetail(permissionCheck));
    }

    /**
     * 记录@ResourcePermission注解的资源权限检查操作
     */
    @Around("@annotation(resourcePermission)")
    public Object logResourcePermission(ProceedingJoinPoint joinPoint, ResourcePermission resourcePermission) throws Throwable {
        return logPermissionOperation(joinPoint, "RESOURCE_PERMISSION", createResourcePermissionDetail(resourcePermission));
    }

    /**
     * 记录权限管理相关的Controller操作
     */
    @Around("execution(* com.sjdddd.sojbackend.controller.PermissionManagementController.*(..))")
    public Object logPermissionManagement(ProceedingJoinPoint joinPoint) throws Throwable {
        return logPermissionOperation(joinPoint, "PERMISSION_MANAGEMENT", null);
    }

    /**
     * 通用权限操作日志记录方法
     */
    private Object logPermissionOperation(ProceedingJoinPoint joinPoint, String operationType, String additionalDetail) throws Throwable {
        long startTime = System.currentTimeMillis();
        String methodName = joinPoint.getSignature().getDeclaringTypeName() + "." + joinPoint.getSignature().getName();

        // 获取当前用户
        User currentUser = getCurrentUser();
        Long userId = currentUser != null ? currentUser.getId() : null;

        // 获取请求信息
        String requestInfo = getRequestInfo();

        try {
            // 执行原方法
            Object result = joinPoint.proceed();

            // 异步记录成功日志
            asyncLogOperation(userId, operationType, methodName, joinPoint.getArgs(),
                            true, null, additionalDetail, requestInfo, startTime);

            return result;

        } catch (Exception e) {
            // 异步记录失败日志
            asyncLogOperation(userId, operationType, methodName, joinPoint.getArgs(),
                            false, e.getMessage(), additionalDetail, requestInfo, startTime);
            throw e;
        }
    }

    /**
     * 异步记录操作日志
     */
    @Async
    public void asyncLogOperation(Long userId, String operationType, String methodName, Object[] args,
                                boolean success, String errorMessage, String additionalDetail,
                                String requestInfo, long startTime) {
        try {
            long duration = System.currentTimeMillis() - startTime;

            // 构建操作详情
            Map<String, Object> operationDetail = new HashMap<>();
            operationDetail.put("method", methodName);
            operationDetail.put("duration", duration + "ms");
            operationDetail.put("parameters", sanitizeParameters(args));
            operationDetail.put("requestInfo", requestInfo);

            if (additionalDetail != null) {
                operationDetail.put("additionalInfo", additionalDetail);
            }

            String detailJson = objectMapper.writeValueAsString(operationDetail);

            // 记录日志
            permissionLogService.recordOperationLogAsync(
                userId,
                getCurrentUserName(userId),
                operationType,
                "PERMISSION", // targetType
                userId, // targetId
                getCurrentUserName(userId), // targetName
                operationDetail,
                success,
                errorMessage,
                getCurrentClientIp(), // clientIp
                getCurrentUserAgent() // userAgent
            );

        } catch (Exception e) {
            // 日志记录失败不应影响业务流程
            log.error("异步记录权限操作日志失败", e);
        }
    }

    /**
     * 创建权限检查操作详情
     */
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

    /**
     * 创建资源权限检查操作详情
     */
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

    /**
     * 获取当前用户
     */
    private User getCurrentUser() {
        try {
            RequestAttributes requestAttributes = RequestContextHolder.currentRequestAttributes();
            HttpServletRequest request = ((ServletRequestAttributes) requestAttributes).getRequest();
            return userService.getLoginUser(request);
        } catch (Exception e) {
            log.debug("获取当前用户失败", e);
            return null;
        }
    }

    /**
     * 获取请求信息
     */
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

    /**
     * 获取客户端真实IP地址
     */
    private String getClientIpAddress(HttpServletRequest request) {
        String[] headers = {"X-Forwarded-For", "Proxy-Client-IP", "WL-Proxy-Client-IP",
                           "HTTP_CLIENT_IP", "HTTP_X_FORWARDED_FOR"};

        for (String header : headers) {
            String ip = request.getHeader(header);
            if (ip != null && ip.length() > 0 && !"unknown".equalsIgnoreCase(ip)) {
                // 多级代理的情况，取第一个IP
                return ip.split(",")[0].trim();
            }
        }

        return request.getRemoteAddr();
    }

    /**
     * 参数脱敏处理
     */
    private Object[] sanitizeParameters(Object[] args) {
        if (args == null || args.length == 0) {
            return args;
        }

        Object[] sanitizedArgs = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            sanitizedArgs[i] = sanitizeObject(args[i]);
        }

        return sanitizedArgs;
    }

    /**
     * 对象脱敏处理
     */
    private Object sanitizeObject(Object obj) {
        if (obj == null) {
            return null;
        }

        // 基本类型直接返回
        if (obj instanceof String || obj instanceof Number || obj instanceof Boolean) {
            return obj;
        }

        try {
            // 将对象转换为Map进行脱敏
            @SuppressWarnings("unchecked")
            Map<String, Object> objMap = objectMapper.convertValue(obj, Map.class);
            return sanitizeMap(objMap);
        } catch (Exception e) {
            // 脱敏失败时返回对象类名
            return obj.getClass().getSimpleName() + "@" + Integer.toHexString(obj.hashCode());
        }
    }

    /**
     * Map脱敏处理
     */
    private Map<String, Object> sanitizeMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }

        Map<String, Object> sanitizedMap = new HashMap<>();
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            // 检查是否为敏感字段
            if (isSensitiveField(key)) {
                sanitizedMap.put(key, MASK_VALUE);
            } else if (value instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nestedMap = (Map<String, Object>) value;
                sanitizedMap.put(key, sanitizeMap(nestedMap));
            } else {
                sanitizedMap.put(key, value);
            }
        }

        return sanitizedMap;
    }

    /**
     * 判断是否为敏感字段
     */
    private boolean isSensitiveField(String fieldName) {
        if (fieldName == null) {
            return false;
        }

        return PASSWORD_PATTERN.matcher(fieldName).matches() ||
               TOKEN_PATTERN.matcher(fieldName).matches();
    }

    /**
     * 获取当前用户名
     */
    private String getCurrentUserName(Long userId) {
        try {
            User user = getCurrentUser();
            return user != null ? user.getUserName() : "系统用户";
        } catch (Exception e) {
            log.debug("获取用户名失败, userId: {}", userId, e);
            return "未知用户";
        }
    }

    /**
     * 获取当前客户端IP
     */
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

    /**
     * 获取当前用户代理
     */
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
