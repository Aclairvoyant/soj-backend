package com.sjdddd.sojbackend.model.dto.question;

import lombok.Data;
import java.util.List;

/**
 * 子任务配置
 */
@Data
public class SubtaskConfig {

    /**
     * 子任务编号（从1开始）
     */
    private Integer subtaskNumber;

    /**
     * 子任务名称
     */
    private String subtaskName;

    /**
     * 子任务描述
     */
    private String description;

    /**
     * 子任务分数
     */
    private Integer score;

    /**
     * 子任务权重（用于加权计算）
     */
    private Double weight;

    /**
     * 子任务包含的测试点范围
     * 例如：[1, 5] 表示测试点1到5
     */
    private List<Integer> testCaseRange;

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
     * ALL_OR_NOTHING - 全部通过才得分（OI传统模式）
     * PROPORTIONAL - 按通过比例得分（IOI模式）
     * FIRST_FAIL - 遇到第一个失败就停止，前面通过的按比例得分
     * MIN_CASE - 取最低测试点得分作为子任务得分
     */
    private String scoringMethod;

    /**
     * 时间限制（如果不同于全局配置）
     */
    private Long timeLimit;

    /**
     * 内存限制（如果不同于全局配置）
     */
    private Long memoryLimit;

    /**
     * 是否启用Special Judge
     */
    private Boolean enableSpecialJudge;

    /**
     * Special Judge代码或检查器路径
     */
    private String specialJudgeCode;

}