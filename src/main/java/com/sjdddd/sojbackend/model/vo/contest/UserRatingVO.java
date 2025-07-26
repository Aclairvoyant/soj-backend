package com.sjdddd.sojbackend.model.vo.contest;

import com.sjdddd.sojbackend.model.vo.UserVO;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 用户积分视图对象
 */
@Data
public class UserRatingVO implements Serializable {

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户信息
     */
    private UserVO user;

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
     * 积分排名
     */
    private Integer rank;

    /**
     * 积分等级
     */
    private String ratingLevel;

    /**
     * 积分等级颜色
     */
    private String ratingColor;

    /**
     * 最近积分变化
     */
    private Integer recentChange;

    private static final long serialVersionUID = 1L;
}
