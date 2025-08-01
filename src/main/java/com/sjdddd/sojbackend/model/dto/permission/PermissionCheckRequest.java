package com.sjdddd.sojbackend.model.dto.permission;

import java.io.Serializable;
import lombok.Data;

/**
 * 权限检查请求
 */
@Data
public class PermissionCheckRequest implements Serializable {
    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 权限操作代码
     */
    private String action;

    /**
     * 资源类型（可选，用于资源级权限检查）
     */
    private String resourceType;

    /**
     * 资源ID（可选，用于资源级权限检查）
     */
    private Long resourceId;

    private static final long serialVersionUID = 1L;
}