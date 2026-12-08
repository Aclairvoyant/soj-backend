package com.sjdddd.sojbackend.model.dto.permission;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 角色权限配置请求
 *
 * @author sjdddd
 */
@Data
@Schema(description = "角色权限配置请求")
public class RolePermissionConfigRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "权限操作ID列表", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "权限操作ID列表不能为空")
    private List<Long> actionIds;

    @Schema(description = "配置原因")
    private String reason;
}