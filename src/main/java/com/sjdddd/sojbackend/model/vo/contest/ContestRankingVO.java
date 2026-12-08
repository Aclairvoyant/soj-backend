package com.sjdddd.sojbackend.model.vo.contest;

import com.sjdddd.sojbackend.model.vo.UserVO;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * 比赛排名视图对象
 */
@Data
public class ContestRankingVO implements Serializable {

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
     * 提交次数
     */
    private Integer submitCount;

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
     * 题目结果列表
     */
    private List<ContestProblemResult> problemResults;

    /**
     * 是否封榜
     */
    private Boolean isFrozen;

    private static final long serialVersionUID = 1L;
}
