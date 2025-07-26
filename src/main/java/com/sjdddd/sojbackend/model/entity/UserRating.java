package com.sjdddd.sojbackend.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 用户积分
 * @TableName user_rating
 */
@TableName(value = "user_rating")
@Data
public class UserRating implements Serializable {
    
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
     * 当前积分
     */
    private Integer currentRating;
    
    /**
     * 历史最高积分
     */
    private Integer maxRating;
    
    /**
     * 参赛次数
     */
    private Integer contestCount;
    
    /**
     * 最后参赛时间
     */
    private Date lastContestTime;
    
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