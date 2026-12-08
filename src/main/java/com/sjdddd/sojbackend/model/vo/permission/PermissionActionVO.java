package com.sjdddd.sojbackend.model.vo.permission;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "权限操作视图对象")
public class PermissionActionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "操作ID")
    private Long id;

    @Schema(description = "操作名称")
    private String actionName;

    @Schema(description = "操作代码")
    private String actionCode;

    @Schema(description = "所属模块ID")
    private Long moduleId;

    @Schema(description = "所属模块名称")
    private String moduleName;

    @Schema(description = "所属模块代码")
    private String moduleCode;

    @Schema(description = "操作描述")
    private String description;

    @Schema(description = "创建时间")
    private Date createTime;

    @Schema(description = "更新时间")
    private Date updateTime;
}
