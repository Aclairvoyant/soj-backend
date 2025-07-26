package com.sjdddd.sojbackend.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 比赛排名
 * @TableName contest_ranking
 */
@TableName(value = "contest_ranking")
@Data
public class ContestRanking implements Serializable {

    /**
     * ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 比赛ID
     */
    private Long contestId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 排名
     */
    @TableField("`rank`")
    private Integer rank;

    /**
     * 总分
     */
    private Integer totalScore;

    /**
     * 解题数量
     */
    private Integer solvedCount;

    /**
     * 总用时(分钟)
     */
    private Integer totalTime;

    /**
     * 各题得分详情(JSON)
     */
    private String problemScores;

    /**
     * 最后提交时间
     */
    private Date lastSubmitTime;

    /**
     * 是否虚拟参赛
     */
    private Integer isVirtual;

    /**
     * 虚拟参赛ID
     */
    private Long virtualParticipationId;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    /**
     * 是否删除
     */
    @TableLogic
    private Integer isDelete;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}
