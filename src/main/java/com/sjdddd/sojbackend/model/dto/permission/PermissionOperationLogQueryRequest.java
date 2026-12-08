package com.sjdddd.sojbackend.model.dto.permission;

import com.sjdddd.sojbackend.common.PageRequest;
import java.io.Serializable;
import java.util.Date;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 权限操作日志查询请求
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class PermissionOperationLogQueryRequest extends PageRequest implements Serializable {
    /**
     * 操作人ID
     */
    private Long operatorId;

    /**
     * 操作人姓名
     */
    private String operatorName;

    /**
     * 操作类型
     */
    private String operationType;

    /**
     * 目标类型
     */
    private String targetType;
    private String targetName;

    /**
     * 操作结果
     */
    private Integer operationResult;

    /**
     * 开始时间
     */
    @org.springframework.format.annotation.DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date startTime;

    /**
     * 结束时间
     */
    @org.springframework.format.annotation.DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date endTime;

    private static final long serialVersionUID = 1L;
}
