package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.sjdddd.sojbackend.model.dto.contest.ContestQueryRequest;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.vo.contest.ContestQuestionVO;
import com.sjdddd.sojbackend.model.vo.contest.ContestVO;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 比赛服务
 */
public interface ContestService extends IService<Contest> {

    /**
     * 校验比赛信息
     */
    void validContest(Contest contest, boolean add);

    /**
     * 获取查询条件
     */
    QueryWrapper<Contest> getQueryWrapper(ContestQueryRequest contestQueryRequest);

    /**
     * 获取比赛封装
     */
    ContestVO getContestVO(Contest contest, HttpServletRequest request);

    /**
     * 分页获取比赛封装
     */
    Page<ContestVO> getContestVOPage(Page<Contest> contestPage, HttpServletRequest request);

    /**
     * 获取比赛列表封装
     */
    List<ContestVO> getContestVOList(List<Contest> contestList, HttpServletRequest request);

    /**
     * 创建比赛
     */
    Long createContest(Contest contest, List<Long> questionIds, List<Integer> questionScores);

    /**
     * 更新比赛
     */
    boolean updateContest(Contest contest, List<Long> questionIds, List<Integer> questionScores);

    /**
     * 删除比赛
     */
    boolean deleteContest(Long contestId);

    /**
     * 获取比赛详情
     */
    ContestVO getContestDetail(Long contestId, HttpServletRequest request);

    /**
     * 获取公开比赛列表
     */
    List<ContestVO> getPublicContests(HttpServletRequest request);

    /**
     * 获取进行中的比赛列表
     */
    List<ContestVO> getRunningContests(HttpServletRequest request);

    /**
     * 获取即将开始的比赛列表
     */
    List<ContestVO> getUpcomingContests(Integer hours, HttpServletRequest request);

    /**
     * 检查比赛访问权限
     */
    boolean checkContestAccess(Contest contest, String password);

    /**
     * 更新比赛状态
     */
    boolean updateContestStatus(Long contestId, Integer status);

    /**
     * 批量更新比赛状态
     */
    boolean batchUpdateContestStatus(List<Long> contestIds, Integer status);

    /**
     * 获取用户创建的比赛
     */
    List<ContestVO> getUserCreatedContests(Long userId, HttpServletRequest request);

    /**
     * 检查用户是否可以管理比赛
     */
    boolean canManageContest(Contest contest, Long userId);

    /**
     * 获取比赛统计信息
     */
    ContestVO getContestStats(Long contestId, HttpServletRequest request);

    /**
     * 获取我的比赛报名列表
     */
    List<ContestVO> getMyRegistrations(Long userId, int page, int size);

    /**
     * 检查是否可以查看比赛题目
     */
    boolean canViewContestQuestions(Contest contest, User user);

    /**
     * 获取比赛题目列表
     */
    List<ContestQuestionVO> getContestQuestions(Long contestId);

    /**
     * 获取比赛单个题目详情
     */
    ContestQuestionVO getContestQuestion(Long contestId, Long questionId);

    /**
     * 获取比赛题目数量
     */
    int getContestQuestionCount(Long contestId);

    /**
     * 管理员获取比赛题目列表（包含答案和用例）
     */
    List<com.sjdddd.sojbackend.model.vo.contest.ContestQuestionVO> getContestQuestionsForAdmin(Long contestId);
}
