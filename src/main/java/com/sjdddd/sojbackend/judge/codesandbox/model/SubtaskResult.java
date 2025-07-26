package com.sjdddd.sojbackend.judge.codesandbox.model;

import lombok.Data;
import java.util.List;

/**
 * 子任务得分结果
 */
@Data
public class SubtaskResult {

    /**
     * 子任务编号（从1开始）
     */
    private Integer subtaskNumber;

    /**
     * 子任务名称
     */
    private String subtaskName;

    /**
     * 子任务得分
     */
    private Integer score;

    /**
     * 子任务满分
     */
    private Integer fullScore;

    /**
     * 得分率
     */
    private Double scoreRate;

    /**
     * 子任务状态：PASSED（全部通过），PARTIAL（部分通过），FAILED（未通过）
     */
    private String status;

    /**
     * 子任务包含的测试点编号列表
     */
    private List<Integer> testCaseNumbers;

    /**
     * 通过的测试点数量
     */
    private Integer passedCases;

    /**
     * 总测试点数量
     */
    private Integer totalCases;

    /**
     * 子任务依赖的其他子任务编号列表
     * 只有依赖的子任务全部通过，当前子任务才能得分
     */
    private List<Integer> dependencies;

    /**
     * 是否启用依赖检查
     */
    private Boolean enableDependency;

    /**
     * 子任务的计分方式：
     * ALL_OR_NOTHING - 全部通过才得分
     * PROPORTIONAL - 按通过比例得分
     * FIRST_FAIL - 遇到第一个失败就停止
     */
    private String scoringMethod;

}