package com.sjdddd.sojbackend.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 比赛报名
 * @TableName contest_registration
 */
@TableName(value = "contest_registration")
@Data
public class ContestRegistration implements Serializable {
    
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
     * 报名状态：0-待审核, 1-已通过, 2-已拒绝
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