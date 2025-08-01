package com.sjdddd.sojbackend.model.dto.permission;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 角色更新请求
 *
 * @author sjdddd
 */
@Data
@ApiModel(description = "角色更新请求")
public class RoleUpdateRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "角色名称", required = true)
    @NotBlank(message = "角色名称不能为空")
    @Size(max = 50, message = "角色名称长度不能超过50字符")
    private String roleName;

    @ApiModelProperty(value = "角色描述")
    @Size(max = 255, message = "角色描述长度不能超过255字符")
    private String description;
}