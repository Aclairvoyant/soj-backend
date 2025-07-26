package com.sjdddd.sojbackend.model.dto.emergency;

import lombok.Data;

import java.io.Serializable;

/**
 * 题目更新通知请求
 */
@Data
public class ProblemUpdateNoticeRequest implements Serializable {
    
    /**
     * 比赛ID
     */
    private Long contestId;
    
    /**
     * 题目ID
     */
    private Long questionId;
    
    /**
     * 通知标题
     */
    private String title;
    
    /**
     * 更新内容描述
     */
    private String updateContent;
    
    /**
     * 优先级
     */
    private Integer priority;
    
    private static final long serialVersionUID = 1L;
}
