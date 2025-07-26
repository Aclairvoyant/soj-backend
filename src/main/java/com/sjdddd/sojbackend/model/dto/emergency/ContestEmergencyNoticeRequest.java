package com.sjdddd.sojbackend.model.dto.emergency;

import lombok.Data;

import java.io.Serializable;

/**
 * 比赛紧急通知请求
 */
@Data
public class ContestEmergencyNoticeRequest implements Serializable {
    
    /**
     * 比赛ID
     */
    private Long contestId;
    
    /**
     * 通知标题
     */
    private String title;
    
    /**
     * 通知内容
     */
    private String content;
    
    /**
     * 优先级 1:低 2:中 3:高 4:紧急
     */
    private Integer priority;
    
    private static final long serialVersionUID = 1L;
}
