package com.sjdddd.sojbackend.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 比赛题目
 * @TableName contest_question
 */
@TableName(value = "contest_question")
@Data
public class ContestQuestion implements Serializable {
    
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
     * 题目ID
     */
    private Long questionId;
    
    /**
     * 题目排序
     */
    private Integer sortOrder;
    
    /**
     * 题目分数（OI/IOI赛制）
     */
    private Integer score;
    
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