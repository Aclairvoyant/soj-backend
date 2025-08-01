package com.sjdddd.sojbackend.model.dto.permission;

import java.io.Serializable;
import lombok.Data;

/**
 * 用户角色修改请求
 */
@Data
public class UserRoleUpdateRequest implements Serializable {
    /**
     * 角色代码
     */
    private String roleCode;

    /**
     * 修改原因
     */
    private String reason;

    private static final long serialVersionUID = 1L;
}