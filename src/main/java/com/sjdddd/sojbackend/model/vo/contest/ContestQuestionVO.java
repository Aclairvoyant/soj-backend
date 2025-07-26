package com.sjdddd.sojbackend.model.vo.contest;

import lombok.Data;

import java.io.Serializable;

/**
 * 比赛题目视图对象
 */
@Data
public class ContestQuestionVO implements Serializable {

    /**
     * 题目ID
     */
    private Long questionId;

    /**
     * 题目顺序
     */
    private Integer sortOrder;

    /**
     * 题目别名（A,B,C...）
     */
    private String titleAlias;

    /**
     * 题目分数（OI/IOI赛制）
     */
    private Integer score;

    /**
     * 题目标题
     */
    private String title;

    /**
     * 题目内容
     */
    private String content;

    /**
     * 题目标签
     */
    private String tags;

    /**
     * 题目提交数
     */
    private Integer submitNum;

    /**
     * 题目通过数
     */
    private Integer acceptedNum;

    /**
     * 用户提交状态：0-未提交，1-已提交未通过，2-已通过
     */
    private Integer userSubmitStatus;

    /**
     * 用户提交次数
     */
    private Integer userSubmitCount;

    /**
     * 用户最高得分
     */
    private Integer userBestScore;

    /**
     * 判题配置
     */
    private String judgeConfig;

    /**
     * 题目答案
     */
    private String answer;

    /**
     * 测试用例
     */
    private String judgeCase;

    private static final long serialVersionUID = 1L;
}
