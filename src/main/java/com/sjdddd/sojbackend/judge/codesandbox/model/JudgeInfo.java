package com.sjdddd.sojbackend.judge.codesandbox.model;

import lombok.Data;
import java.util.List;

/**
 * 题目判题信息
 */
@Data
public class JudgeInfo {

    /**
     * 程序执行信息
     */
    private String message;

    /**
     * 消耗内存 KB
     */
    private Long memory;

    /**
     * 消耗时间 ms
     */
    private Long time;

    /**
     * 得分
     */
    private Integer score;

    /**
     * 子任务得分详情（OI/IOI赛制）
     * JSON字符串格式存储子任务得分信息
     */
    private String subtaskScores;

    /**
     * 测试点得分详情列表
     * 记录每个测试点的详细执行结果
     */
    private List<TestCaseResult> testCaseResults;

}
