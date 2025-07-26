package com.sjdddd.sojbackend.model.vo.contest;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * OI比赛题目结果
 */
@Data
public class OIProblemResult implements Serializable {

    /**
     * 题目ID
     */
    private Long questionId;

    /**
     * 题目别名（A, B, C...）
     */
    private String titleAlias;

    /**
     * 题目标题
     */
    private String title;

    /**
     * 当前得分
     */
    private Integer score;

    /**
     * 满分
     */
    private Integer fullScore;

    /**
     * 得分率
     */
    private Double scoreRate;

    /**
     * 状态：0-未提交，1-已提交未满分，2-满分通过
     */
    private Integer status;

    /**
     * 状态名称
     */
    private String statusName;

    /**
     * 提交次数
     */
    private Integer submitCount;

    /**
     * 最高分提交时间
     */
    private Date bestSubmitTime;

    /**
     * 最后提交时间
     */
    private Date lastSubmitTime;

    /**
     * 总用时（从比赛开始到最高分提交的时间，分钟）
     */
    private Integer totalTime;

    /**
     * 是否首次满分
     */
    private Boolean isFirstFullScore;

    /**
     * 最高分的提交记录
     */
    private OISubmissionRecord bestSubmission;

    /**
     * 所有提交记录
     */
    private List<OISubmissionRecord> submissionRecords;

    private static final long serialVersionUID = 1L;
}