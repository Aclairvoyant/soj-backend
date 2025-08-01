package com.sjdddd.sojbackend.model.dto.permission;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 角色权限配置请求
 *
 * @author sjdddd
 */
@Data
@ApiModel(description = "角色权限配置请求")
public class RolePermissionConfigRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "权限操作ID列表", required = true)
    @NotNull(message = "权限操作ID列表不能为空")
    private List<Long> actionIds;

    @ApiModelProperty(value = "配置原因")
    private String reason;
}