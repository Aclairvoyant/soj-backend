package com.sjdddd.sojbackend.model.vo.contest;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * ACM提交记录
 */
@Data
public class ACMSubmissionRecord implements Serializable {
    
    /**
     * 提交ID
     */
    private Long submissionId;
    
    /**
     * 提交时间
     */
    private Date submitTime;
    
    /**
     * 编程语言
     */
    private String language;
    
    /**
     * 判题状态：0-待判题, 1-判题中, 2-通过, 3-失败
     */
    private Integer status;
    
    /**
     * 状态名称
     */
    private String statusName;
    
    /**
     * 得分
     */
    private Integer score;
    
    /**
     * 判题信息
     */
    private String judgeInfo;
    
    /**
     * 用时（毫秒）
     */
    private Long timeUsed;
    
    /**
     * 内存使用（KB）
     */
    private Long memoryUsed;
    
    /**
     * 是否为通过的提交
     */
    private Boolean isAccepted;
    
    /**
     * 从比赛开始到提交的时间（分钟）
     */
    private Integer timeFromStart;
    
    private static final long serialVersionUID = 1L;
}