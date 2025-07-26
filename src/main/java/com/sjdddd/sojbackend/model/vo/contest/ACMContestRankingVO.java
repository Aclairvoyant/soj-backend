package com.sjdddd.sojbackend.model.vo.contest;

import com.sjdddd.sojbackend.model.vo.UserVO;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * ACM比赛排名视图对象（包含详细做题记录和尝试次数）
 */
@Data
public class ACMContestRankingVO implements Serializable {

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户信息
     */
    private UserVO user;

    /**
     * 排名
     */
    private Integer rank;

    /**
     * 总分
     */
    private Integer totalScore;

    /**
     * 总用时（分钟）
     */
    private Integer totalTime;

    /**
     * 通过题目数
     */
    private Integer acceptCount;

    /**
     * 总提交次数
     */
    private Integer totalSubmitCount;

    /**
     * 总罚时（分钟）- 包括所有题目的罚时（不仅限于已通过的题目）
     */
    private Integer totalPenaltyTime;

    /**
     * 最后提交时间
     */
    private Date lastSubmitTime;

    /**
     * 参赛类型：0-正式参赛，1-虚拟参赛
     */
    private Integer participationType;

    /**
     * 参赛类型名称
     */
    private String participationTypeName;

    /**
     * 是否为虚拟排名
     */
    private Boolean isVirtualRank;

    /**
     * 虚拟参赛开始时间
     */
    private Date virtualStartTime;

    /**
     * 题目详细结果列表（包含每道题的尝试次数和做题记录）
     */
    private List<ACMProblemResult> problemResults;

    /**
     * 是否封榜
     */
    private Boolean isFrozen;

    private static final long serialVersionUID = 1L;
}