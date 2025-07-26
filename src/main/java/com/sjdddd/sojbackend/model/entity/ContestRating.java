package com.sjdddd.sojbackend.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 比赛积分
 * @TableName contest_rating
 */
@TableName(value = "contest_rating")
@Data
public class ContestRating implements Serializable {

    /**
     * 主键ID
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
     * 参赛前积分
     */
    private Integer oldRating;

    /**
     * 参赛后积分
     */
    private Integer newRating;

    /**
     * 积分变化
     */
    private Integer ratingChange;

    /**
     * 比赛排名
     */
    @TableField("`rank`")
    private Integer rank;

    /**
     * 表现分
     */
    private Integer performance;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    /**
     * 是否删除 0-否 1-是
     */
    @TableLogic
    private Integer isDelete;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}
