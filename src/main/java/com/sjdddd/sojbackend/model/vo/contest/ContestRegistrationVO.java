package com.sjdddd.sojbackend.model.vo.contest;

import com.sjdddd.sojbackend.model.vo.UserVO;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 比赛报名视图对象
 */
@Data
public class ContestRegistrationVO implements Serializable {

    /**
     * 报名ID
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
     * 报名时间
     */
    private Date registerTime;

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

    private static final long serialVersionUID = 1L;
}
