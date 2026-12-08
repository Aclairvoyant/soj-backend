package com.sjdddd.sojbackend.model.vo.permission;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 权限模块视图对象
 *
 * @author sjdddd
 */
@Data
@Schema(description = "权限模块视图对象")
public class PermissionModuleVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "模块ID")
    private Long id;

    @Schema(description = "模块名称")
    private String moduleName;

    @Schema(description = "模块代码")
    private String moduleCode;

    @Schema(description = "父模块ID")
    private Long parentId;

    @Schema(description = "模块层级")
    private Integer moduleLevel;

    @Schema(description = "排序序号")
    private Integer sortOrder;

    @Schema(description = "模块描述")
    private String description;

    @Schema(description = "状态(0:禁用,1:启用)")
    private Integer status;

    @Schema(description = "创建时间")
    private Date createTime;

    @Schema(description = "更新时间")
    private Date updateTime;
}
