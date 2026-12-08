package com.sjdddd.sojbackend.model.dto.contest;

import com.sjdddd.sojbackend.common.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.Date;

/**
 * 比赛查询请求
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class ContestQueryRequest extends PageRequest implements Serializable {
    
    /**
     * 比赛ID
     */
    private Long id;

    private Boolean onlyRegistered;
    
    /**
     * 比赛标题
     */
    private String title;
    
    /**
     * 赛制类型：1-ACM, 2-OI, 3-IOI
     */
    private Integer type;
    
    /**
     * 比赛状态：0-未开始，1-进行中，2-已结束
     */
    private Integer status;
    
    /**
     * 是否公开：0-私有，1-公开
     */
    private Integer isPublic;
    
    /**
     * 创建者ID
     */
    private Long creatorId;
    
    /**
     * 开始时间查询范围（开始）
     */
    private Date startTimeFrom;
    
    /**
     * 开始时间查询范围（结束）
     */
    private Date startTimeTo;
    
    /**
     * 是否允许虚拟参赛
     */
    private Integer allowVirtual;
    
    private static final long serialVersionUID = 1L;
}