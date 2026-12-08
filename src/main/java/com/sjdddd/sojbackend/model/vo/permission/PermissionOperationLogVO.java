package com.sjdddd.sojbackend.model.vo.permission;

import java.io.Serializable;
import java.util.Date;
import java.util.Map;
import lombok.Data;

/**
 * 权限操作日志视图对象
 */
@Data
public class PermissionOperationLogVO implements Serializable {
    /**
     * 日志ID
     */
    private Long id;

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

    /**
     * 目标ID
     */
    private Long targetId;

    /**
     * 目标名称
     */
    private String targetName;

    /**
     * 操作详情(原始JSON字符串)
     */
    private String operationDetails;

    /**
     * 操作详情(解析后的Map对象)
     */
    private Map<String, Object> operationDetailsMap;

    /**
     * 操作结果(0:失败,1:成功)
     */
    private Integer operationResult;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 客户端IP
     */
    private String clientIp;

    /**
     * 创建时间
     */
    private Date createTime;

    private static final long serialVersionUID = 1L;
}