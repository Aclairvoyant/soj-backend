package com.sjdddd.sojbackend.model.vo.contest;

import com.sjdddd.sojbackend.model.vo.UserVO;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 虚拟参赛视图对象
 */
@Data
public class VirtualParticipationVO implements Serializable {

    /**
     * ID
     */
    private Long id;

    /**
     * 比赛ID
     */
    private Long contestId;

    /**
     * 比赛标题
     */
    private String contestTitle;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户信息
     */
    private UserVO user;

    /**
     * 虚拟参赛开始时间
     */
    private Date startTime;

    /**
     * 比赛时长（分钟）
     */
    private Integer duration;

    /**
     * 状态：0-未开始，1-进行中，2-已结束
     */
    private Integer status;

    /**
     * 状态名称
     */
    private String statusName;

    /**
     * 是否计入积分：0-不计入，1-计入
     */
    private Integer isRated;

    /**
     * 剩余时间（毫秒）
     */
    private Long remainingTime;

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
