package com.sjdddd.sojbackend.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 比赛提交
 * @TableName contest_submission
 */
@TableName(value = "contest_submission")
@Data
public class ContestSubmission implements Serializable {
    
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
     * 题目ID
     */
    private Long questionId;
    
    /**
     * 提交时间
     */
    private Date submitTime;
    
    /**
     * 编程语言
     */
    private String language;
    
    /**
     * 代码
     */
    private String code;
    
    /**
     * 判题状态
     */
    private Integer status;
    
    /**
     * 判题信息
     */
    private String judgeInfo;
    
    /**
     * 得分
     */
    private Integer score;
    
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