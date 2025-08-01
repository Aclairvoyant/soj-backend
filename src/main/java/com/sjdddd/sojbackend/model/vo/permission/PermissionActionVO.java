package com.sjdddd.sojbackend.model.vo.permission;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 权限操作视图对象
 *
 * @author sjdddd
 */
@Data
@ApiModel(description = "权限操作视图对象")
public class PermissionActionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "操作ID")
    private Long id;

    @ApiModelProperty(value = "操作名称")
    private String actionName;

    @ApiModelProperty(value = "操作代码")
    private String actionCode;

    @ApiModelProperty(value = "所属模块ID")
    private Long moduleId;

    @ApiModelProperty(value = "所属模块名称")
    private String moduleName;

    @ApiModelProperty(value = "所属模块代码")
    private String moduleCode;

    @ApiModelProperty(value = "操作描述")
    private String description;

    @ApiModelProperty(value = "创建时间")
    private Date createTime;

    @ApiModelProperty(value = "更新时间")
    private Date updateTime;
}
