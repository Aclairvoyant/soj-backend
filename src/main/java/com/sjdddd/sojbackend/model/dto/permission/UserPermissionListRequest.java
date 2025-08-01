package com.sjdddd.sojbackend.model.dto.permission;

import com.sjdddd.sojbackend.common.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 用户权限列表查询请求
 *
 * @author sjdddd
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class UserPermissionListRequest extends PageRequest implements Serializable {

    /**
     * 角色代码筛选
     */
    private String roleCode;

    /**
     * 用户名模糊搜索
     */
    private String userName;

    /**
     * 用户账号模糊搜索
     */
    private String userAccount;

    /**
     * 排序字段 (createTime, userName, userRole)
     */
    private String sortField;

    /**
     * 排序方向 (asc, desc)
     */
    private String sortOrder;

    private static final long serialVersionUID = 1L;
}