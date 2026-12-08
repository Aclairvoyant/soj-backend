package com.sjdddd.sojbackend.model.dto.permission;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量角色更新请求
 *
 * @author sjdddd
 */
@Data
public class BatchRoleUpdateRequest implements Serializable {

    /**
     * 用户ID列表
     */
    private List<Long> userIds;

    /**
     * 目标角色代码
     */
    private String targetRoleCode;

    /**
     * 操作原因
     */
    private String reason;

    private static final long serialVersionUID = 1L;
}