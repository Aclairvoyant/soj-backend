package com.sjdddd.sojbackend.model.vo.permission;

import java.io.Serializable;
import java.util.Date;
import lombok.Data;

/**
 * 角色管理视图对象
 */
@Data
public class RoleManagementVO implements Serializable {
    /**
     * 角色ID
     */
    private Long id;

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
     * 状态(0:禁用,1:启用)
     */
    private Integer status;

    /**
     * 用户数量
     */
    private Long userCount;

    /**
     * 权限数量
     */
    private Long permissionCount;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    private static final long serialVersionUID = 1L;
}