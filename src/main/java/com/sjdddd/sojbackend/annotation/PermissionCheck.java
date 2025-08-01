package com.sjdddd.sojbackend.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 权限检查注解
 *
 * 用于标记需要进行权限检查的方法或类，支持基于角色和模块操作的权限控制
 *
 * @author sjdddd
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface PermissionCheck {

    /**
     * 需要的权限操作代码
     * 格式: module:action (如: "question_manage:create", "contest_manage:edit")
     *
     * @return 权限操作代码数组
     */
    String[] permissions() default {};

    /**
     * 权限逻辑类型
     * AND: 需要所有权限都满足
     * OR: 只需要满足任一权限
     *
     * @return 权限逻辑类型
     */
    LogicType logic() default LogicType.AND;

    /**
     * 必须具有的角色（向后兼容@AuthCheck）
     *
     * @return 角色代码
     */
    String mustRole() default "";

    /**
     * 是否允许资源所有者访问
     * 当设置为true时，如果用户是资源的所有者，则无需检查权限
     *
     * @return 是否允许所有者访问
     */
    boolean allowOwner() default false;

    /**
     * 权限检查失败时的错误信息
     *
     * @return 错误信息
     */
    String message() default "权限不足";


    /**
     * 权限逻辑类型枚举
     */
    enum LogicType {
        /**
         * AND逻辑：需要满足所有权限
         */
        AND,

        /**
         * OR逻辑：只需满足任一权限
         */
        OR
    }
}
