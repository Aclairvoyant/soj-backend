package com.sjdddd.sojbackend.model.vo.permission;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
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
@ApiModel(description = "权限模块视图对象")
public class PermissionModuleVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "模块ID")
    private Long id;

    @ApiModelProperty(value = "模块名称")
    private String moduleName;

    @ApiModelProperty(value = "模块代码")
    private String moduleCode;

    @ApiModelProperty(value = "父模块ID")
    private Long parentId;

    @ApiModelProperty(value = "模块层级")
    private Integer moduleLevel;

    @ApiModelProperty(value = "排序序号")
    private Integer sortOrder;

    @ApiModelProperty(value = "模块描述")
    private String description;

    @ApiModelProperty(value = "状态(0:禁用,1:启用)")
    private Integer status;

    @ApiModelProperty(value = "创建时间")
    private Date createTime;

    @ApiModelProperty(value = "更新时间")
    private Date updateTime;
}
