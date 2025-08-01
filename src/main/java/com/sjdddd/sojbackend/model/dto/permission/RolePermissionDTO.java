package com.sjdddd.sojbackend.model.dto.permission;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 角色权限传输对象
 */
@Data
public class RolePermissionDTO implements Serializable {
    /**
     * 角色ID
     */
    private Long roleId;

    /**
     * 角色名称
     */
    private String roleName;

    /**
     * 角色代码
     */
    private String roleCode;

    /**
     * 角色描述
     */
    private String description;

    /**
     * 权限操作ID列表
     */
    private List<Long> actionIds;

    /**
     * 权限代码列表
     */
    private List<String> permissionCodes;

    /**
     * 模块权限列表
     */
    private List<ModulePermission> modulePermissions;

    /**
     * 模块权限传输对象
     */
    @Data
    public static class ModulePermission implements Serializable {
        /**
         * 模块ID
         */
        private Long moduleId;

        /**
         * 模块代码
         */
        private String moduleCode;

        /**
         * 模块名称
         */
        private String moduleName;

        /**
         * 操作权限列表
         */
        private List<String> actions;

        private static final long serialVersionUID = 1L;
    }

    private static final long serialVersionUID = 1L;
}