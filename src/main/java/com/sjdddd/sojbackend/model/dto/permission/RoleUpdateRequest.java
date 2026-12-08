package com.sjdddd.sojbackend.model.dto.permission;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.Serializable;

/**
 * 角色更新请求
 *
 * @author sjdddd
 */
@Data
@Schema(description = "角色更新请求")
public class RoleUpdateRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "角色名称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "角色名称不能为空")
    @Size(max = 50, message = "角色名称长度不能超过50字符")
    private String roleName;

    @Schema(description = "角色描述")
    @Size(max = 255, message = "角色描述长度不能超过255字符")
    private String description;
}