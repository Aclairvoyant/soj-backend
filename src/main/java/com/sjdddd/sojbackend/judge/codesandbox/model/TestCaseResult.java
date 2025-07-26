package com.sjdddd.sojbackend.judge.codesandbox.model;

import lombok.Data;

/**
 * 单个测试点的执行结果
 */
@Data
public class TestCaseResult {

    /**
     * 测试点编号（从1开始）
     */
    private Integer caseNumber;

    /**
     * 所属子任务编号（从1开始，没有子任务则为0）
     */
    private Integer subtaskNumber;

    /**
     * 执行状态：ACCEPTED, WRONG_ANSWER, TIME_LIMIT_EXCEEDED, MEMORY_LIMIT_EXCEEDED, RUNTIME_ERROR, etc.
     */
    private String status;

    /**
     * 执行时间（毫秒）
     */
    private Long time;

    /**
     * 内存使用（KB）
     */
    private Long memory;

    /**
     * 得分
     */
    private Integer score;

    /**
     * 满分
     */
    private Integer fullScore;

    /**
     * 错误信息（如果有）
     */
    private String errorMessage;

    /**
     * 是否通过
     */
    private Boolean passed;

}