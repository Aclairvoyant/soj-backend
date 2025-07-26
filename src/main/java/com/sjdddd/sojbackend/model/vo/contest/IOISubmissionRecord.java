package com.sjdddd.sojbackend.model.vo.contest;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;
import java.util.Map;

/**
 * IOI比赛提交记录（支持子任务得分）
 */
@Data
public class IOISubmissionRecord implements Serializable {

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
     * 状态：0-待判题，1-判题中，2-通过，3-失败
     */
    private Integer status;

    /**
     * 状态名称
     */
    private String statusName;

    /**
     * 总得分
     */
    private Integer score;

    /**
     * 总满分
     */
    private Integer fullScore;

    /**
     * 得分率
     */
    private Double scoreRate;

    /**
     * 判题信息
     */
    private String judgeInfo;

    /**
     * 详细判题消息
     */
    private String judgeMessage;

    /**
     * 使用时间（毫秒）
     */
    private Long timeUsed;

    /**
     * 使用内存（KB）
     */
    private Long memoryUsed;

    /**
     * 从比赛开始到提交的时间（分钟）
     */
    private Integer timeFromStart;

    /**
     * 是否为最高分提交
     */
    private Boolean isBestScore;

    /**
     * 子任务得分详情
     * Key: 子任务编号
     * Value: 该子任务的得分
     */
    private Map<String, Integer> subtaskScores;

    /**
     * 子任务状态详情
     * Key: 子任务编号
     * Value: 该子任务的状态
     */
    private Map<String, String> subtaskStatuses;

    /**
     * 完成的子任务数量
     */
    private Integer completedSubtaskCount;

    /**
     * 总子任务数量
     */
    private Integer totalSubtaskCount;

    private static final long serialVersionUID = 1L;
}