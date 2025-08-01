package com.sjdddd.sojbackend.model.dto.permission;

import java.io.Serializable;
import java.util.Date;
import java.util.List;
import lombok.Data;
import org.joda.time.DateTime;

/**
 * 用户权限传输对象
 */
@Data
public class UserPermissionDTO implements Serializable {
    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户名
     */
    private String userName;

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
     * 角色级别
     */
    private Integer roleLevel;

    /**
     * 权限列表
     */
    private List<ModulePermissionDTO> permissions;

    /**
     * 资源权限列表
     */
    private List<ResourcePermission> resourcePermissions;

    /**
     * 模块权限传输对象
     */
    @Data
    public static class ModulePermissionDTO implements Serializable {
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

    /**
     * 资源权限传输对象
     */
    @Data
    public static class ResourcePermission implements Serializable {
        /**
         * 资源类型
         */
        private String resourceType;

        /**
         * 资源ID
         */
        private Long resourceId;

        /**
         * 操作代码
         */
        private String actionCode;

        /**
         * 是否授权
         */
        private Boolean granted;

        /**
         * 过期时间
         */
        private Date expireTime;

        private static final long serialVersionUID = 1L;
    }

    private static final long serialVersionUID = 1L;
}
