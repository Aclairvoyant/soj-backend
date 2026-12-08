package com.sjdddd.sojbackend.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 虚拟参赛
 * @TableName contest_virtual_participation
 */
@TableName(value = "contest_virtual_participation")
@Data
public class ContestVirtualParticipation implements Serializable {
    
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
     * 虚拟参赛开始时间
     */
    private Date startTime;

    private Integer duration;

    private Date endTime;
    
    
    
    /**
     * 状态：0-等待开始, 1-进行中, 2-已结束
     */
    private Integer status;
    
    /**
     * 是否计入积分：0-不计入，1-计入
     */
    private Integer isRated;
    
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