package com.sjdddd.sojbackend.model.dto.question;

import lombok.Data;

/**
 * 题目用例
 */
@Data
public class JudgeCase {

    /**
     * 输入用例
     */
    private String input;

    /**
     * 输出用例
     */
    private String output;

    /**
     * 测试点编号（从1开始）
     */
    private Integer caseNumber;

    /**
     * 所属子任务编号（从1开始，没有子任务则为0）
     */
    private Integer subtaskNumber;

    /**
     * 测试点分数（OI/IOI赛制）
     */
    private Integer score;

    /**
     * 测试点权重（用于计算子任务得分）
     */
    private Double weight;

    /**
     * 测试点描述
     */
    private String description;

    /**
     * 是否为样例（样例通常不计分）
     */
    private Boolean isSample;

}
