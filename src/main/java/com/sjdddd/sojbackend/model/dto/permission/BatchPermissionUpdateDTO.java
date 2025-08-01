package com.sjdddd.sojbackend.model.dto.permission;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 批量权限更新传输对象
 */
@Data
public class BatchPermissionUpdateDTO implements Serializable {
    /**
     * 用户ID列表
     */
    private List<Long> userIds;

    /**
     * 操作类型（change_role, assign_permission等）
     */
    private String operation;

    /**
     * 角色代码（用于角色变更操作）
     */
    private String roleCode;

    /**
     * 权限操作ID列表（用于权限分配操作）
     */
    private List<Long> actionIds;

    /**
     * 操作原因
     */
    private String reason;

    private static final long serialVersionUID = 1L;
}