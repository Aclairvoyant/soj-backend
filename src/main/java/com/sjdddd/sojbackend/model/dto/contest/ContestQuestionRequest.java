package com.sjdddd.sojbackend.model.dto.contest;

import lombok.Data;

import java.io.Serializable;

/**
 * 比赛题目请求
 */
@Data
public class ContestQuestionRequest implements Serializable {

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

    private static final long serialVersionUID = 1L;
}
