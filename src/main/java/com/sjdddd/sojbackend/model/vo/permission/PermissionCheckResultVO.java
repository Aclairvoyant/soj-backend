package com.sjdddd.sojbackend.model.vo.permission;

import java.io.Serializable;
import lombok.Data;

/**
 * 权限检查结果视图对象
 */
@Data
public class PermissionCheckResultVO implements Serializable {
    /**
     * 是否有权限
     */
    private Boolean hasPermission;

    /**
     * 权限检查原因
     */
    private String reason;

    /**
     * 用户角色
     */
    private String userRole;

    /**
     * 用户角色级别
     */
    private Integer roleLevel;

    /**
     * 需要的权限
     */
    private String requiredPermission;

    private static final long serialVersionUID = 1L;
}