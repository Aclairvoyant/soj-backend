package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.sjdddd.sojbackend.model.entity.ContestQuestion;
import com.sjdddd.sojbackend.model.vo.contest.ContestQuestionVO;

import java.util.List;
import java.util.Map;

/**
 * 比赛题目服务
 */
public interface ContestQuestionService extends IService<ContestQuestion> {

    /**
     * 根据比赛ID获取题目列表
     */
    List<ContestQuestion> getByContestId(Long contestId);

    /**
     * 根据比赛ID获取题目VO列表
     */
    List<ContestQuestionVO> getContestQuestionVOList(Long contestId, Long userId);

    /**
     * 根据比赛ID删除题目
     */
    boolean removeByContestId(Long contestId);

    /**
     * 检查题目是否存在于比赛中
     */
    boolean existsInContest(Long contestId, Long questionId);

    /**
     * 获取比赛题目数量
     */
    int getQuestionCount(Long contestId);

    /**
     * 获取比赛中题目的最大顺序号
     */
    int getMaxOrder(Long contestId);

    /**
     * 根据比赛ID和题目别名获取题目
     */
    ContestQuestion getByContestIdAndAlias(Long contestId, String alias);

    /**
     * 批量保存比赛题目
     */
    boolean saveBatch(List<ContestQuestion> contestQuestions);

    /**
     * 根据比赛ID列表批量获取题目
     */
    Map<Long, List<ContestQuestion>> getQuestionsByContestIds(List<Long> contestIds);

    /**
     * 将题目列表转换为VO列表
     */
    List<ContestQuestionVO> getContestQuestionVOList(List<ContestQuestion> contestQuestions);

    /**
     * 获取比赛题目VO列表（新方法）
     */
    List<ContestQuestionVO> getContestQuestionVOList(Long contestId, boolean includeAnswer);

    /**
     * 获取单个比赛题目VO
     */
    ContestQuestionVO getContestQuestionVO(Long contestId, Long questionId, boolean includeAnswer);

    /**
     * 获取比赛题目数量（重命名方法）
     */
    int getContestQuestionCount(Long contestId);
}