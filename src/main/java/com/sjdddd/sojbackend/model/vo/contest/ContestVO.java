package com.sjdddd.sojbackend.model.vo.contest;

import com.sjdddd.sojbackend.model.vo.UserVO;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * 比赛视图对象
 */
@Data
public class ContestVO implements Serializable {

    /**
     * 比赛ID
     */
    private Long id;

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
    private Integer contestType;

    /**
     * 赛制类型名称
     */
    private String contestTypeName;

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
     * 是否公开：0-私有，1-公开
     */
    private Integer isPublic;

    /**
     * 最大参赛人数
     */
    private Integer maxParticipants;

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
     * 比赛状态：0-未开始，1-进行中，2-已结束
     */
    private Integer status;

    /**
     * 比赛状态名称
     */
    private String statusName;

    /**
     * 参赛人数
     */
    private Integer participantCount;

    /**
     * 是否已报名
     */
    private Boolean isRegistered;

    /**
     * 是否可以报名
     */
    private Boolean canRegister;

    /**
     * 是否可以开始虚拟参赛
     */
    private Boolean canStartVirtual;

    /**
     * 创建者信息
     */
    private UserVO creator;

    /**
     * 比赛题目列表
     */
    private List<ContestQuestionVO> questions;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    private static final long serialVersionUID = 1L;
}
