package com.sjdddd.sojbackend.model.vo.permission;

import java.io.Serializable;
import java.util.Date;
import java.util.List;
import lombok.Data;

/**
 * 用户权限视图对象
 */
@Data
public class UserPermissionVO implements Serializable {
    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户名
     */
    private String userName;

    /**
     * 用户昵称
     */
    private String userAccount;

    /**
     * 用户头像
     */
    private String userAvatar;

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
    private String roleDescription;

    /**
     * 角色级别
     */
    private Integer roleLevel;

    /**
     * 权限版本号
     */
    private Integer permissionVersion;

    /**
     * 最后登录时间
     */
    private Date lastLoginTime;

    /**
     * 权限模块列表
     */
    private List<ModulePermissionVO> permissions;

    /**
     * 模块权限视图对象
     */
    @Data
    public static class ModulePermissionVO implements Serializable {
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
        private List<ActionPermissionVO> actions;

        private static final long serialVersionUID = 1L;
    }

    /**
     * 操作权限视图对象
     */
    @Data
    public static class ActionPermissionVO implements Serializable {
        /**
         * 操作代码
         */
        private String actionCode;

        /**
         * 操作名称
         */
        private String actionName;

        /**
         * 是否有权限
         */
        private Boolean hasPermission;

        private static final long serialVersionUID = 1L;
    }

    private static final long serialVersionUID = 1L;
}