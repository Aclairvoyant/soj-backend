package com.sjdddd.sojbackend.model.dto.permission;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 角色创建请求
 */
@Data
public class RoleAddRequest implements Serializable {
    /**
     * 角色名称
     */
    private String roleName;

    /**
     * 角色代码
     */
    private String roleCode;

    /**
     * 角色级别
     */
    private Integer roleLevel;

    /**
     * 角色描述
     */
    private String description;

    /**
     * 权限操作代码列表
     */
    private List<String> permissions;

    private static final long serialVersionUID = 1L;
}