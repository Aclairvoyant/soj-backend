package com.sjdddd.sojbackend.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 资源权限检查注解
 * 
 * 用于检查用户对特定资源的操作权限，支持动态获取资源ID和类型
 * 
 * @author sjdddd
 */
@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface ResourcePermission {

    /**
     * 资源类型
     * 如: "question", "contest", "post"等
     * 
     * @return 资源类型字符串
     */
    String resourceType();
    
    /**
     * 资源ID参数名
     * 从方法参数中获取资源ID，支持嵌套属性
     * 如: "questionId", "request.contestId", "dto.resourceId"
     * 
     * @return 资源ID参数名
     */
    String resourceIdParam();
    
    /**
     * 需要的操作权限
     * 如: "view", "edit", "delete"等
     * 
     * @return 操作权限代码
     */
    String action();
    
    /**
     * 是否允许资源所有者访问
     * 当设置为true时，如果用户是资源的所有者，则无需检查权限
     * 
     * @return 是否允许所有者访问
     */
    boolean allowOwner() default true;
    
    /**
     * 所有者ID参数名（可选）
     * 从方法参数中获取资源所有者ID进行比较
     * 如果不设置，则通过资源查询获取所有者信息
     * 
     * @return 所有者ID参数名
     */
    String ownerIdParam() default "";
    
    /**
     * 权限检查失败时的错误信息
     * 
     * @return 错误信息
     */
    String message() default "对该资源的操作权限不足";
}