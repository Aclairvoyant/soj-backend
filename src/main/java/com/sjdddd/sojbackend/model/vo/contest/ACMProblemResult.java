package com.sjdddd.sojbackend.model.vo.contest;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * ACM比赛题目结果（包含详细尝试记录）
 */
@Data
public class ACMProblemResult implements Serializable {
    
    /**
     * 题目ID
     */
    private Long questionId;
    
    /**
     * 题目别名（A,B,C...）
     */
    private String titleAlias;
    
    /**
     * 题目标题
     */
    private String title;
    
    /**
     * 得分
     */
    private Integer score;
    
    /**
     * 提交次数（总尝试次数）
     */
    private Integer submitCount;
    
    /**
     * 通过次数
     */
    private Integer acceptCount;
    
    /**
     * 罚时（分钟）
     */
    private Integer penaltyTime;
    
    /**
     * 首次通过时间
     */
    private Date firstAcceptTime;
    
    /**
     * 最后提交时间
     */
    private Date lastSubmitTime;
    
    /**
     * 状态：0-未提交, 1-已提交未通过, 2-已通过
     */
    private Integer status;
    
    /**
     * 状态名称
     */
    private String statusName;
    
    /**
     * 是否首次通过
     */
    private Boolean isFirstAccept;
    
    /**
     * 总用时（从比赛开始到首次通过的时间，分钟）
     */
    private Integer totalTime;
    
    /**
     * 错误提交次数（通过前的失败次数）
     */
    private Integer wrongSubmitCount;
    
    /**
     * 详细提交记录
     */
    private List<ACMSubmissionRecord> submissionRecords;
    
    private static final long serialVersionUID = 1L;
}