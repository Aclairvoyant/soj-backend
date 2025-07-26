package com.sjdddd.sojbackend.model.vo.contest;

import com.sjdddd.sojbackend.model.vo.UserVO;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * OI比赛排名视图对象（按总分排序，支持部分分）
 */
@Data
public class OIContestRankingVO implements Serializable {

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
     * 总满分
     */
    private Integer totalFullScore;

    /**
     * 得分率
     */
    private Double scoreRate;

    /**
     * 总用时（分钟）
     */
    private Integer totalTime;

    /**
     * 完全通过题目数
     */
    private Integer fullScoreCount;

    /**
     * 有分数的题目数
     */
    private Integer partialScoreCount;

    /**
     * 总提交次数
     */
    private Integer totalSubmitCount;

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
     * 题目详细结果列表（包含每道题的得分情况）
     */
    private List<OIProblemResult> problemResults;

    /**
     * 是否封榜
     */
    private Boolean isFrozen;

    private static final long serialVersionUID = 1L;
}