package com.sjdddd.sojbackend.model.dto.question;

import lombok.Data;
import java.util.List;

/**
 * 题目配置
 */
@Data
public class JudgeConfig {

    /**
     * 时间限制 毫秒ms
     */
    private Long timeLimit;

    /**
     * 内存限制 KB
     */
    private Long memoryLimit;

    /**
     * 堆栈限制 KB
     */
    private Long stackLimit;

    /**
     * 是否启用子任务模式（OI/IOI赛制）
     */
    private Boolean enableSubtasks;

    /**
     * 子任务配置列表
     */
    private List<SubtaskConfig> subtasks;

    /**
     * 总分数（所有子任务分数之和）
     */
    private Integer totalScore;

    /**
     * 计分方式：
     * SUM - 所有子任务得分相加
     * MIN - 取最低子任务得分
     * WEIGHTED - 按权重计算
     */
    private String scoringMethod;

}
