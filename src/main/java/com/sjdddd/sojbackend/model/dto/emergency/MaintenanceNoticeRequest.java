package com.sjdddd.sojbackend.model.dto.emergency;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 系统维护通知请求
 */
@Data
public class MaintenanceNoticeRequest implements Serializable {
    
    /**
     * 维护标题
     */
    private String title;
    
    /**
     * 维护内容
     */
    private String content;
    
    /**
     * 维护开始时间
     */
    private Date startTime;
    
    /**
     * 维护结束时间
     */
    private Date endTime;
    
    private static final long serialVersionUID = 1L;
}
