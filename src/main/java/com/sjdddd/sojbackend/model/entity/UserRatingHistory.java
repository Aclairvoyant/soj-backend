package com.sjdddd.sojbackend.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 积分历史记录
 * @TableName user_rating_history
 */
@TableName(value = "user_rating_history")
@Data
public class UserRatingHistory implements Serializable {
    
    /**
     * ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 比赛ID
     */
    private Long contestId;
    
    /**
     * 比赛前积分
     */
    private Integer oldRating;
    
    /**
     * 比赛后积分
     */
    private Integer newRating;
    
    /**
     * 积分变化
     */
    private Integer ratingChange;
    
    /**
     * 积分变化原因
     */
    private String reason;
    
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