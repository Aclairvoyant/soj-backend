package com.sjdddd.sojbackend.model.vo.contest;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 积分历史记录视图对象
 */
@Data
public class UserRatingHistoryVO implements Serializable {
    
    /**
     * ID
     */
    private Long id;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 用户名
     */
    private String userName;
    
    /**
     * 用户头像
     */
    private String userAvatar;
    
    /**
     * 比赛ID
     */
    private Long contestId;
    
    /**
     * 比赛标题
     */
    private String contestTitle;
    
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
     * 比赛排名
     */
    private Integer rankInContest;
    
    /**
     * 参赛人数
     */
    private Integer participantsCount;
    
    /**
     * 创建时间
     */
    private Date createTime;
    
    /**
     * 积分变化类型：增加/减少
     */
    private String changeType;
    
    /**
     * 积分变化颜色
     */
    private String changeColor;
    
    private static final long serialVersionUID = 1L;
}