package com.sjdddd.sojbackend.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 比赛
 * @TableName contest
 */
@TableName(value = "contest")
@Data
public class Contest implements Serializable {
    
    /**
     * 比赛ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Integer ratingSettled;

    private Integer revealStatus;

    private String revealedUserIds;
    
    /**
     * 比赛标题
     */
    private String title;
    
    /**
     * 比赛描述
     */
    private String description;
    
    /**
     * 赛制类型：1-ACM, 2-OI, 3-IOI
     */
    private Integer type;
    
    /**
     * 比赛开始时间
     */
    private Date startTime;
    
    /**
     * 比赛结束时间
     */
    private Date endTime;
    
    /**
     * 报名开始时间
     */
    private Date registerStartTime;
    
    /**
     * 报名结束时间
     */
    private Date registerEndTime;
    
    /**
     * 比赛时长(分钟)
     */
    private Integer duration;
    
    /**
     * 是否公开：0-私有，1-公开
     */
    private Integer isPublic;
    
    /**
     * 最大参赛人数
     */
    private Integer maxParticipants;
    
    /**
     * 比赛密码（私有比赛）
     */
    private String password;
    
    /**
     * 罚时时间（ACM赛制，分钟）
     */
    private Integer penaltyTime;
    
    /**
     * 是否允许虚拟参赛：0-不允许，1-允许
     */
    private Integer allowVirtual;
    
    /**
     * 虚拟参赛开始时间
     */
    private Date virtualStartTime;
    
    /**
     * 虚拟参赛结束时间
     */
    private Date virtualEndTime;
    
    /**
     * 创建者ID
     */
    private Long creatorId;
    
    /**
     * 比赛状态：0-未开始，1-进行中，2-已结束
     */
    private Integer status;
    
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