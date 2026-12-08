package com.sjdddd.sojbackend.model.vo.permission;

import java.io.Serializable;
import java.util.Date;
import java.util.List;
import lombok.Data;

/**
 * 批量操作结果视图对象
 */
@Data
public class BatchOperationResultVO implements Serializable {
    /**
     * 任务ID
     */
    private String taskId;

    /**
     * 操作状态(processing, completed, failed)
     */
    private String status;

    /**
     * 总数量
     */
    private Integer totalCount;

    /**
     * 成功数量
     */
    private Integer successCount;

    /**
     * 失败数量
     */
    private Integer failedCount;

    /**
     * 操作详情
     */
    private List<BatchItemResultVO> details;

    /**
     * 开始时间
     */
    private Date startTime;

    /**
     * 结束时间
     */
    private Date endTime;

    /**
     * 批量操作单项结果
     */
    @Data
    public static class BatchItemResultVO implements Serializable {
        /**
         * 用户ID
         */
        private Long userId;

        /**
         * 用户名
         */
        private String userName;

        /**
         * 操作结果
         */
        private Boolean success;

        /**
         * 错误信息
         */
        private String errorMessage;

        private static final long serialVersionUID = 1L;
    }

    private static final long serialVersionUID = 1L;
}