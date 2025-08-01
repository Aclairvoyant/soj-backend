package com.sjdddd.sojbackend.aop;

import com.sjdddd.sojbackend.annotation.PermissionCheck;
import com.sjdddd.sojbackend.annotation.ResourcePermission;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.enums.UserRoleEnum;
import com.sjdddd.sojbackend.service.PermissionService;
import com.sjdddd.sojbackend.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.List;

/**
 * 权限检查切面
 *
 * 处理@PermissionCheck和@ResourcePermission注解的权限验证
 * 集成缓存机制提升权限检查性能
 *
 * @author sjdddd
 */
@Aspect
@Component
@Slf4j
public class PermissionAspect {

    @Resource
    private PermissionService permissionService;

    @Resource
    private UserService userService;

    /**
     * 处理@PermissionCheck注解的权限检查
     */
    @Around("@annotation(permissionCheck)")
    public Object doPermissionCheck(ProceedingJoinPoint joinPoint, PermissionCheck permissionCheck) throws Throwable {
        try {
            // 获取当前登录用户
            User loginUser = getCurrentUser();

            // 检查角色权限（向后兼容@AuthCheck的mustRole功能）
            if (StringUtils.isNotBlank(permissionCheck.mustRole())) {
                checkRolePermission(loginUser, permissionCheck.mustRole());
            }

            // 检查模块操作权限
            if (permissionCheck.permissions().length > 0) {
                checkActionPermissions(loginUser.getId(), permissionCheck);
            }

            // 通过权限验证，执行原方法
            return joinPoint.proceed();

        } catch (BusinessException e) {
            // 重新抛出业务异常
            throw e;
        } catch (Exception e) {
            log.error("权限检查过程中发生异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "权限检查失败");
        }
    }

    /**
     * 处理@ResourcePermission注解的资源权限检查
     */
    @Around("@annotation(resourcePermission)")
    public Object doResourcePermissionCheck(ProceedingJoinPoint joinPoint, ResourcePermission resourcePermission) throws Throwable {
        try {
            // 获取当前登录用户
            User loginUser = getCurrentUser();

            // 从方法参数中获取资源ID
            Long resourceId = extractResourceId(joinPoint, resourcePermission.resourceIdParam());
            if (resourceId == null) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "无法获取资源ID");
            }

            // 检查是否为资源所有者
            if (resourcePermission.allowOwner()) {
                if (isResourceOwner(joinPoint, resourcePermission, loginUser.getId(), resourceId)) {
                    log.debug("用户{}是资源{}的所有者，允许访问", loginUser.getId(), resourceId);
                    return joinPoint.proceed();
                }
            }

            // 检查资源权限
            boolean hasPermission = permissionService.hasResourcePermission(
                loginUser.getId(),
                resourcePermission.resourceType(),
                resourceId,
                resourcePermission.action()
            );

            if (!hasPermission) {
                log.warn("用户{}对资源{}({})的{}操作权限检查失败",
                    loginUser.getId(), resourcePermission.resourceType(), resourceId, resourcePermission.action());
                throw new BusinessException(ErrorCode.NO_AUTH_ERROR, resourcePermission.message());
            }

            // 通过权限验证，执行原方法
            return joinPoint.proceed();

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("资源权限检查过程中发生异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "资源权限检查失败");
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
     * 检查角色权限
     */
    private void checkRolePermission(User loginUser, String mustRole) {
        UserRoleEnum requiredRole = UserRoleEnum.getEnumByValue(mustRole);
        if (requiredRole == null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无效的角色要求");
        }

        String userRole = loginUser.getUserRole();
        UserRoleEnum currentRole = UserRoleEnum.getEnumByValue(userRole);

        // 被封号用户直接拒绝
        if (currentRole == UserRoleEnum.BAN) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "用户已被封号");
        }

        // 检查角色级别
        if (currentRole == null || !currentRole.isHigherOrEqualThan(requiredRole)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "角色权限不足");
        }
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
     * 从方法参数中提取资源ID
     */
    private Long extractResourceId(ProceedingJoinPoint joinPoint, String resourceIdParam) {
        try {
            Object[] args = joinPoint.getArgs();
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Parameter[] parameters = signature.getMethod().getParameters();

            // 处理嵌套属性，如 "request.questionId"
            String[] parts = resourceIdParam.split("\\.");
            String paramName = parts[0];

            // 找到对应的参数
            for (int i = 0; i < parameters.length; i++) {
                if (parameters[i].getName().equals(paramName)) {
                    Object paramValue = args[i];

                    if (paramValue == null) {
                        return null;
                    }

                    // 如果没有嵌套属性，直接返回
                    if (parts.length == 1) {
                        return convertToLong(paramValue);
                    }

                    // 处理嵌套属性
                    for (int j = 1; j < parts.length; j++) {
                        paramValue = getFieldValue(paramValue, parts[j]);
                        if (paramValue == null) {
                            return null;
                        }
                    }

                    return convertToLong(paramValue);
                }
            }

            return null;
        } catch (Exception e) {
            log.error("提取资源ID失败, resourceIdParam: {}", resourceIdParam, e);
            return null;
        }
    }

    /**
     * 获取对象字段值
     */
    private Object getFieldValue(Object obj, String fieldName) {
        try {
            Field field = obj.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.get(obj);
        } catch (Exception e) {
            log.debug("无法获取字段值: {}.{}", obj.getClass().getSimpleName(), fieldName);
            return null;
        }
    }

    /**
     * 转换为Long类型
     */
    private Long convertToLong(Object value) {
        if (value == null) {
            return null;
        }

        if (value instanceof Long) {
            return (Long) value;
        }

        if (value instanceof Integer) {
            return ((Integer) value).longValue();
        }

        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException e) {
                return null;
            }
        }

        return null;
    }

    /**
     * 检查是否为资源所有者
     */
    private boolean isResourceOwner(ProceedingJoinPoint joinPoint, ResourcePermission resourcePermission,
                                   Long userId, Long resourceId) {
        // 如果指定了所有者ID参数，从参数中获取
        if (StringUtils.isNotBlank(resourcePermission.ownerIdParam())) {
            Long ownerId = extractResourceId(joinPoint, resourcePermission.ownerIdParam());
            return userId.equals(ownerId);
        }

        // TODO: 这里可以根据资源类型查询数据库获取所有者信息
        // 目前简化处理，后续可以扩展
        return false;
    }
}
