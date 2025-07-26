package com.sjdddd.sojbackend.model.vo.contest;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 比赛题目结果
 */
@Data
public class ContestProblemResult implements Serializable {
    
    /**
     * 题目ID
     */
    private Long questionId;
    
    /**
     * 题目别名（A,B,C...）
     */
    private String titleAlias;
    
    /**
     * 得分
     */
    private Integer score;
    
    /**
     * 提交次数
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
    
    private static final long serialVersionUID = 1L;
}