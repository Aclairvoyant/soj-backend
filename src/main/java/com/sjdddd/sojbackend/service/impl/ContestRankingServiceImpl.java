package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.mapper.ContestRankingMapper;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.model.vo.contest.*;
import com.sjdddd.sojbackend.model.enums.ContestTypeEnum;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.service.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 比赛排名服务实现
 */
@Service
@Slf4j
public class ContestRankingServiceImpl extends ServiceImpl<ContestRankingMapper, ContestRanking>
        implements ContestRankingService {

    @Resource
    private ContestService contestService;

    @Resource
    private UserService userService;

    @Resource
    private ContestSubmissionService contestSubmissionService;

    @Resource
    private ContestQuestionService contestQuestionService;

    @Resource
    private QuestionService questionService;

    @Resource
    private ContestRegistrationService contestRegistrationService;

    @Override
    public ContestRanking calculateUserRanking(Long contestId, Long userId) {
        // 获取用户在比赛中的所有提交
        List<ContestSubmission> submissions = contestSubmissionService.list(
                new QueryWrapper<ContestSubmission>()
                        .eq("contestId", contestId)
                        .eq("userId", userId)
                        .eq("isVirtual", 0)
                        .orderByAsc("submitTime")
        );

        ContestRanking ranking = new ContestRanking();
        ranking.setContestId(contestId);
        ranking.setUserId(userId);
        ranking.setIsVirtual(0);

        // 计算排名数据
        calculateRankingData(ranking, submissions);

        return ranking;
    }

    @Override
    public ContestRanking calculateVirtualRanking(Long contestId, Long userId) {
        // 获取用户在虚拟参赛中的所有提交
        List<ContestSubmission> submissions = contestSubmissionService.list(
                new QueryWrapper<ContestSubmission>()
                        .eq("contestId", contestId)
                        .eq("userId", userId)
                        .eq("isVirtual", 1)
                        .orderByAsc("submitTime")
        );

        ContestRanking ranking = new ContestRanking();
        ranking.setContestId(contestId);
        ranking.setUserId(userId);
        ranking.setIsVirtual(1);

        // 计算排名数据
        calculateRankingData(ranking, submissions);

        return ranking;
    }

    @Override
    public List<ContestRanking> calculateRanking(Long contestId) {
        List<ContestRanking> rankings = new ArrayList<>();

        // 获取所有参赛用户
        List<ContestRegistration> registrations = contestRegistrationService.list(
                new QueryWrapper<ContestRegistration>()
                        .eq("contestId", contestId)
                        .eq("status", 1) // 已通过
        );

        // 如果没有报名数据，尝试从提交记录中获取参赛用户
        if (registrations.isEmpty()) {
            log.info("未找到报名数据，尝试从提交记录获取参赛用户，contestId: {}", contestId);
            List<Long> userIdsFromSubmissions = contestSubmissionService.list(
                new QueryWrapper<ContestSubmission>()
                    .eq("contestId", contestId)
                    .eq("isVirtual", 0)
                    .select("DISTINCT userId")
            ).stream().map(ContestSubmission::getUserId).distinct().collect(Collectors.toList());

            for (Long userId : userIdsFromSubmissions) {
                ContestRanking ranking = calculateUserRanking(contestId, userId);
                if (ranking != null) {
                    rankings.add(ranking);
                }
            }
        } else {
            // 批量计算所有用户排名
            for (ContestRegistration registration : registrations) {
                ContestRanking ranking = calculateUserRanking(contestId, registration.getUserId());
                if (ranking != null) {
                    rankings.add(ranking);
                }
            }
        }

        // 获取比赛信息以确定排序规则
        Contest contest = contestService.getById(contestId);
        String contestType = getContestTypeString(contest);

        // 根据比赛类型进行排序
        switch (contestType.toUpperCase()) {
            case "ACM":
                // ACM规则：先按解题数降序，再按总时间（含罚时）升序
                rankings.sort((r1, r2) -> {
                    int solvedCompare = Integer.compare(r2.getSolvedCount(), r1.getSolvedCount());
                    if (solvedCompare != 0) {
                        return solvedCompare;
                    }
                    return Integer.compare(r1.getTotalTime(), r2.getTotalTime());
                });
                break;
            case "OI":
            case "IOI":
                // OI/IOI规则：先按总分降序，再按提交时间升序
                rankings.sort((r1, r2) -> {
                    int scoreCompare = Integer.compare(r2.getTotalScore(), r1.getTotalScore());
                    if (scoreCompare != 0) {
                        return scoreCompare;
                    }
                    if (r1.getLastSubmitTime() == null) return 1;
                    if (r2.getLastSubmitTime() == null) return -1;
                    return r1.getLastSubmitTime().compareTo(r2.getLastSubmitTime());
                });
                break;
            default:
                // 默认按总分降序排序
                rankings.sort((r1, r2) -> {
                    int scoreCompare = Integer.compare(r2.getTotalScore(), r1.getTotalScore());
                    if (scoreCompare != 0) {
                        return scoreCompare;
                    }
                    return Integer.compare(r1.getTotalTime(), r2.getTotalTime());
                });
                break;
        }

        // 分配排名（处理并列情况）
        if (!rankings.isEmpty()) {
            rankings.get(0).setRank(1);
            for (int i = 1; i < rankings.size(); i++) {
                ContestRanking current = rankings.get(i);
                ContestRanking previous = rankings.get(i - 1);

                // 检查是否与前一名成绩相同
                if (isSameRank(current, previous, contestType)) {
                    current.setRank(previous.getRank()); // 并列排名
                } else {
                    current.setRank(i + 1);
                }
            }
        }

        return rankings;
    }

    /**
     * 判断两个排名是否应该并列
     */
    private boolean isSameRank(ContestRanking current, ContestRanking previous, String contestType) {
        switch (contestType.toUpperCase()) {
            case "ACM":
                return current.getSolvedCount().equals(previous.getSolvedCount())
                    && current.getTotalTime().equals(previous.getTotalTime());
            case "OI":
            case "IOI":
                return current.getTotalScore().equals(previous.getTotalScore());
            default:
                return current.getTotalScore().equals(previous.getTotalScore())
                    && current.getTotalTime().equals(previous.getTotalTime());
        }
    }

    @Override
    public List<ContestRankingVO> getContestRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);

        Page<ContestRanking> rankingPage = new Page<>(page, size);
        QueryWrapper<ContestRanking> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("isDelete", 0)
                .orderByAsc("`rank`");

        Page<ContestRanking> resultPage = this.page(rankingPage, queryWrapper);
        return convertToVOList(resultPage.getRecords());
    }

    @Override
    public List<ContestRankingVO> getOfficialRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);

        Page<ContestRanking> rankingPage = new Page<>(page, size);
        QueryWrapper<ContestRanking> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("isVirtual", 0)
                .eq("isDelete", 0)
                .orderByAsc("`rank`");

        Page<ContestRanking> resultPage = this.page(rankingPage, queryWrapper);
        return convertToVOList(resultPage.getRecords());
    }

    @Override
    public List<ContestRankingVO> getVirtualRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);

        Page<ContestRanking> rankingPage = new Page<>(page, size);
        QueryWrapper<ContestRanking> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("isVirtual", 1)
                .eq("isDelete", 0)
                .orderByAsc("`rank`");

        Page<ContestRanking> resultPage = this.page(rankingPage, queryWrapper);
        return convertToVOList(resultPage.getRecords());
    }

    @Override
    public List<ContestRankingVO> getMixedRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);
        return getContestRanking(contestId, page, size);
    }

    @Override
    public ContestRankingVO getUserRanking(Long contestId, Long userId) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);

        ContestRanking ranking = this.getOne(new QueryWrapper<ContestRanking>()
                .eq("contestId", contestId)
                .eq("userId", userId)
                .eq("isDelete", 0));

        return ranking != null ? convertToVO(ranking) : null;
    }

    @Override
    public Integer getUserRankPosition(Long contestId, Long userId) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);

        ContestRanking ranking = this.getOne(new QueryWrapper<ContestRanking>()
                .eq("contestId", contestId)
                .eq("userId", userId)
                .eq("isDelete", 0));

        return ranking != null ? ranking.getRank() : null;
    }

    @Override
    public boolean batchUpdateRanking(List<ContestRanking> rankings) {
        try {
            return this.updateBatchById(rankings);
        } catch (Exception e) {
            log.error("批量更新排名失败", e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateAllRankings(Long contestId) {
        try {
            log.info("开始更新比赛排名，contestId: {}", contestId);
            long startTime = System.currentTimeMillis();

            // 重新计算排名
            List<ContestRanking> newRankings = calculateRanking(contestId);

            if (!newRankings.isEmpty()) {
                // 批量查询现有排名记录
                List<ContestRanking> existingRankings = this.list(
                    new QueryWrapper<ContestRanking>()
                        .eq("contestId", contestId)
                        .eq("isDelete", 0)
                );

                Map<String, ContestRanking> existingRankingMap = existingRankings.stream()
                    .collect(Collectors.toMap(
                        ranking -> ranking.getContestId() + "_" + ranking.getUserId() + "_" + ranking.getIsVirtual(),
                        ranking -> ranking
                    ));

                List<ContestRanking> toUpdate = new ArrayList<>();
                List<ContestRanking> toInsert = new ArrayList<>();

                // 分类处理更新和插入
                for (ContestRanking newRanking : newRankings) {
                    String key = newRanking.getContestId() + "_" + newRanking.getUserId() + "_" + newRanking.getIsVirtual();
                    ContestRanking existingRanking = existingRankingMap.get(key);

                    if (existingRanking != null) {
                        // 更新现有记录
                        existingRanking.setRank(newRanking.getRank());
                        existingRanking.setTotalScore(newRanking.getTotalScore());
                        existingRanking.setTotalTime(newRanking.getTotalTime());
                        existingRanking.setSolvedCount(newRanking.getSolvedCount());
                        existingRanking.setLastSubmitTime(newRanking.getLastSubmitTime());
                        existingRanking.setUpdateTime(new Date());
                        toUpdate.add(existingRanking);
                    } else {
                        // 创建新记录
                        newRanking.setCreateTime(new Date());
                        newRanking.setUpdateTime(new Date());
                        newRanking.setIsDelete(0);
                        toInsert.add(newRanking);
                    }
                }

                // 批量更新和插入
                if (!toUpdate.isEmpty()) {
                    this.updateBatchById(toUpdate);
                    log.info("批量更新排名记录数量: {}", toUpdate.size());
                }
                if (!toInsert.isEmpty()) {
                    // 使用逐个插入的方式来避免重复键异常
                    insertRankingsSafely(toInsert);
                    log.info("批量插入排名记录数量: {}", toInsert.size());
                }
            }

            long endTime = System.currentTimeMillis();
            log.info("更新比赛排名成功，contestId: {}, 排名数量: {}, 耗时: {}ms",
                contestId, newRankings.size(), (endTime - startTime));
            return true;
        } catch (Exception e) {
            log.error("更新比赛所有排名失败，contestId: {}", contestId, e);
            throw new RuntimeException("更新排名失败", e);
        }
    }

    @Override
    public boolean deleteContestRanking(Long contestId) {
        try {
            return this.remove(new QueryWrapper<ContestRanking>()
                    .eq("contestId", contestId));
        } catch (Exception e) {
            log.error("删除比赛排名失败，contestId: {}", contestId, e);
            return false;
        }
    }

    @Override
    public int getParticipantCount(Long contestId) {
        return Math.toIntExact(this.count(new QueryWrapper<ContestRanking>()
                .eq("contestId", contestId)
                .eq("isDelete", 0)));
    }

    @Override
    public int getOfficialParticipantCount(Long contestId) {
        return Math.toIntExact(this.count(new QueryWrapper<ContestRanking>()
                .eq("contestId", contestId)
                .eq("isVirtual", 0)
                .eq("isDelete", 0)));
    }

    @Override
    public int getVirtualParticipantCount(Long contestId) {
        return Math.toIntExact(this.count(new QueryWrapper<ContestRanking>()
                .eq("contestId", contestId)
                .eq("isVirtual", 1)
                .eq("isDelete", 0)));
    }

    @Override
    public boolean isFrozen(Long contestId) {
        Contest contest = contestService.getById(contestId);
        if (contest == null) {
            return false;
        }

        Date now = new Date();
        // 封榜在比赛结束前1小时开始（ACM赛制常见规则）
        long frozenTimeMillis = contest.getEndTime().getTime() - 60 * 60 * 1000; // 结束前1小时
        Date frozenTime = new Date(frozenTimeMillis);

        return now.after(frozenTime) && now.before(contest.getEndTime());
    }

    @Override
    public List<ContestRankingVO> getFrozenRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);

        // 如果比赛未封榜，返回正常排名
        if (!isFrozen(contestId)) {
            return getContestRanking(contestId, page, size);
        }

        // 获取封榜时间（比赛结束前1小时）
        Contest contest = contestService.getById(contestId);
        long frozenTimeMillis = contest.getEndTime().getTime() - 60 * 60 * 1000;
        Date frozenTime = new Date(frozenTimeMillis);

        Page<ContestRanking> rankingPage = new Page<>(page, size);
        QueryWrapper<ContestRanking> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("isDelete", 0)
                .le("lastSubmitTime", frozenTime)
                .orderByAsc("`rank`");

        Page<ContestRanking> resultPage = this.page(rankingPage, queryWrapper);
        List<ContestRankingVO> voList = convertToVOList(resultPage.getRecords());

        // 标记为封榜状态
        for (ContestRankingVO vo : voList) {
            vo.setIsFrozen(true);
        }

        return voList;
    }

    /**
     * 计算排名数据（优化版本，支持不同比赛类型）
     */
    private void calculateRankingData(ContestRanking ranking, List<ContestSubmission> submissions) {
        if (submissions == null || submissions.isEmpty()) {
            ranking.setTotalScore(0);
            ranking.setTotalTime(0);
            ranking.setSolvedCount(0);
            ranking.setLastSubmitTime(null);
            ranking.setCreateTime(new Date());
            ranking.setUpdateTime(new Date());
            ranking.setIsDelete(0);
            return;
        }

        // 获取比赛信息判断比赛类型
        Contest contest = contestService.getById(ranking.getContestId());
        String contestType = getContestTypeString(contest);

        switch (contestType.toUpperCase()) {
            case "ACM":
                calculateACMRankingData(ranking, submissions);
                break;
            case "OI":
            case "IOI":
                calculateOIRankingData(ranking, submissions);
                break;
            default:
                calculateACMRankingData(ranking, submissions); // 默认ACM规则
                break;
        }

        ranking.setCreateTime(new Date());
        ranking.setUpdateTime(new Date());
        ranking.setIsDelete(0);
    }

    /**
     * ACM比赛排名计算（通过题数为主，时间为辅）
     */
    private void calculateACMRankingData(ContestRanking ranking, List<ContestSubmission> submissions) {
        int totalScore = 0;
        int totalTime = 0;
        int solvedCount = 0;
        Date lastSubmitTime = null;
        Date contestStartTime = getContestStartTime(ranking.getContestId());

        // 按题目分组，每题取最高分
        Map<Long, List<ContestSubmission>> submissionsByQuestion = submissions.stream()
                .collect(Collectors.groupingBy(ContestSubmission::getQuestionId));

        for (Map.Entry<Long, List<ContestSubmission>> entry : submissionsByQuestion.entrySet()) {
            List<ContestSubmission> questionSubmissions = entry.getValue();
            
            // 按时间排序，确保正确计算首次通过和罚时
            questionSubmissions.sort(Comparator.comparing(ContestSubmission::getSubmitTime));

            // ACM规则：找到第一次通过的提交
            boolean foundFirstAccept = false;
            int wrongAttempts = 0;

            for (ContestSubmission submission : questionSubmissions) {
                // 更新最后提交时间
                if (lastSubmitTime == null || submission.getSubmitTime().after(lastSubmitTime)) {
                    lastSubmitTime = submission.getSubmitTime();
                }
                
                if (submission.getScore() > 0 && !foundFirstAccept) {
                    foundFirstAccept = true;
                    solvedCount++;
                    totalScore += submission.getScore();

                    // 计算时间：从比赛开始到首次通过 + 错误尝试罚时
                    long timeMinutes = (submission.getSubmitTime().getTime() - contestStartTime.getTime()) / 60000;
                    int penaltyTime = wrongAttempts * ContestConstant.DEFAULT_PENALTY_TIME; // ACM规则：每次错误尝试增加罚时
                    int questionTime = (int) timeMinutes + penaltyTime;
                    totalTime += questionTime;
                    
                    log.debug("ACM题目通过: questionId={}, 用时={}分钟, 罚时={}分钟({}次错误), 题目总时间={}分钟", 
                            entry.getKey(), timeMinutes, penaltyTime, wrongAttempts, questionTime);
                    break;
                } else if (submission.getScore() == 0) {
                    wrongAttempts++;
                }
            }
            
            // 如果这道题没有通过，记录尝试次数（用于调试）
            if (!foundFirstAccept && wrongAttempts > 0) {
                log.debug("ACM题目未通过: questionId={}, 错误尝试次数={}", entry.getKey(), wrongAttempts);
            }
        }

        ranking.setTotalScore(totalScore);
        ranking.setTotalTime(totalTime);
        ranking.setSolvedCount(solvedCount);
        ranking.setLastSubmitTime(lastSubmitTime);
        
        log.debug("ACM排名计算完成: contestId={}, userId={}, totalScore={}, totalTime={}, solvedCount={}", 
                ranking.getContestId(), ranking.getUserId(), totalScore, totalTime, solvedCount);
    }

    /**
     * OI/IOI比赛排名计算（总分为主）
     */
    private void calculateOIRankingData(ContestRanking ranking, List<ContestSubmission> submissions) {
        int totalScore = 0;
        int totalTime = 0;
        int solvedCount = 0;
        Date lastSubmitTime = null;
        Date contestStartTime = getContestStartTime(ranking.getContestId());

        // 按题目分组，每题取最高分
        Map<Long, ContestSubmission> bestSubmissions = submissions.stream()
                .collect(Collectors.groupingBy(
                        ContestSubmission::getQuestionId,
                        Collectors.maxBy(Comparator.comparingInt(ContestSubmission::getScore))
                ))
                .entrySet().stream()
                .filter(entry -> entry.getValue().isPresent())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> entry.getValue().get()
                ));

        for (ContestSubmission submission : bestSubmissions.values()) {
            totalScore += submission.getScore();
            if (submission.getScore() > 0) {
                solvedCount++;
                // OI规则：计算最高分提交的时间
                long timeMinutes = (submission.getSubmitTime().getTime() - contestStartTime.getTime()) / 60000;
                totalTime += (int) timeMinutes;
            }

            if (lastSubmitTime == null || submission.getSubmitTime().after(lastSubmitTime)) {
                lastSubmitTime = submission.getSubmitTime();
            }
        }

        ranking.setTotalScore(totalScore);
        ranking.setTotalTime(totalTime);
        ranking.setSolvedCount(solvedCount);
        ranking.setLastSubmitTime(lastSubmitTime);
    }

    private Date getContestStartTime(Long contestId) {
        Contest contest = contestService.getById(contestId);
        return contest != null ? contest.getStartTime() : new Date();
    }

    private List<ContestRankingVO> convertToVOList(List<ContestRanking> rankings) {
        return rankings.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    private ContestRankingVO convertToVO(ContestRanking ranking) {
        ContestRankingVO vo = new ContestRankingVO();
        vo.setUserId(ranking.getUserId());
        vo.setRank(ranking.getRank());
        vo.setTotalScore(ranking.getTotalScore());
        vo.setTotalTime(ranking.getTotalTime());
        vo.setAcceptCount(ranking.getSolvedCount());
        vo.setLastSubmitTime(ranking.getLastSubmitTime());
        vo.setParticipationType(ranking.getIsVirtual());
        vo.setParticipationTypeName(ranking.getIsVirtual() == 1 ? "虚拟参赛" : "正式参赛");
        vo.setIsVirtualRank(ranking.getIsVirtual() == 1);

        // 获取用户信息
        User user = userService.getById(ranking.getUserId());
        if (user != null) {
            vo.setUser(userService.getUserVO(user));
        }

        return vo;
    }

    @Override
    public List<ACMContestRankingVO> getACMRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);
        return getACMRankingInternal(contestId, page, size, null);
    }

    @Override
    public List<ACMContestRankingVO> getACMOfficialRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);
        return getACMRankingInternal(contestId, page, size, 0);
    }

    @Override
    public List<ACMContestRankingVO> getACMVirtualRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);
        return getACMRankingInternal(contestId, page, size, 1);
    }

    private List<ACMContestRankingVO> getACMRankingInternal(Long contestId, int page, int size, Integer isVirtual) {
        Page<ContestRanking> rankingPage = new Page<>(page, size);
        QueryWrapper<ContestRanking> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("isDelete", 0);

        if (isVirtual != null) {
            queryWrapper.eq("isVirtual", isVirtual);
        }

        queryWrapper.orderByAsc("`rank`");

        Page<ContestRanking> resultPage = this.page(rankingPage, queryWrapper);
        return convertToACMVOList(resultPage.getRecords(), contestId);
    }

    private List<ACMContestRankingVO> convertToACMVOList(List<ContestRanking> rankings, Long contestId) {
        if (rankings == null || rankings.isEmpty()) {
            return new ArrayList<>();
        }

        // 获取比赛题目信息
        List<ContestQuestion> contestQuestions = contestQuestionService.list(
            new QueryWrapper<ContestQuestion>()
                .eq("contestId", contestId)
                .eq("isDelete", 0)
                .orderByAsc("sortOrder")
        );

        Map<Long, ContestQuestion> questionMap = contestQuestions.stream()
            .collect(Collectors.toMap(ContestQuestion::getQuestionId, q -> q));

        // 获取题目详细信息
        List<Long> questionIds = contestQuestions.stream()
            .map(ContestQuestion::getQuestionId)
            .collect(Collectors.toList());

        Map<Long, Question> questionDetailMap = new HashMap<>();
        if (!questionIds.isEmpty()) {
            List<Question> questions = questionService.listByIds(questionIds);
            questionDetailMap = questions.stream()
                .collect(Collectors.toMap(Question::getId, q -> q));
        }

        // 获取比赛信息用于计算时间
        Contest contest = contestService.getById(contestId);
        Date contestStartTime = contest != null ? contest.getStartTime() : new Date();

        List<ACMContestRankingVO> result = new ArrayList<>();
        for (ContestRanking ranking : rankings) {
            ACMContestRankingVO vo = convertToACMVO(ranking, contestId, questionMap, questionDetailMap, contestStartTime);
            result.add(vo);
        }

        return result;
    }

    private ACMContestRankingVO convertToACMVO(ContestRanking ranking, Long contestId,
                                              Map<Long, ContestQuestion> questionMap,
                                              Map<Long, Question> questionDetailMap,
                                              Date contestStartTime) {
        ACMContestRankingVO vo = new ACMContestRankingVO();
        vo.setUserId(ranking.getUserId());
        vo.setRank(ranking.getRank());
        vo.setTotalScore(ranking.getTotalScore());
        vo.setTotalTime(ranking.getTotalTime());
        vo.setAcceptCount(ranking.getSolvedCount());
        vo.setLastSubmitTime(ranking.getLastSubmitTime());
        vo.setParticipationType(ranking.getIsVirtual());
        vo.setParticipationTypeName(ranking.getIsVirtual() == 1 ? "虚拟参赛" : "正式参赛");
        vo.setIsVirtualRank(ranking.getIsVirtual() == 1);

        // 获取用户信息
        User user = userService.getById(ranking.getUserId());
        if (user != null) {
            vo.setUser(userService.getUserVO(user));
        }

        // 获取用户在比赛中的所有提交
        List<ContestSubmission> submissions = contestSubmissionService.list(
            new QueryWrapper<ContestSubmission>()
                .eq("contestId", contestId)
                .eq("userId", ranking.getUserId())
                .eq("isVirtual", ranking.getIsVirtual())
                .orderByAsc("submitTime")
        );

        vo.setTotalSubmitCount(submissions.size());

        // 构建每道题的结果
        List<ACMProblemResult> problemResults = buildProblemResults(
            submissions, questionMap, questionDetailMap, contestStartTime);
        vo.setProblemResults(problemResults);

        // 计算总罚时（包括所有题目的罚时，不仅仅是已通过的题目）
        int totalPenaltyTime = problemResults.stream()
            .mapToInt(result -> result.getPenaltyTime() != null ? result.getPenaltyTime() : 0)
            .sum();
        vo.setTotalPenaltyTime(totalPenaltyTime);

        return vo;
    }

    private List<ACMProblemResult> buildProblemResults(List<ContestSubmission> submissions,
                                                      Map<Long, ContestQuestion> questionMap,
                                                      Map<Long, Question> questionDetailMap,
                                                      Date contestStartTime) {
        // 按题目分组
        Map<Long, List<ContestSubmission>> submissionsByQuestion = submissions.stream()
            .collect(Collectors.groupingBy(ContestSubmission::getQuestionId));

        List<ACMProblemResult> results = new ArrayList<>();

        // 为每道题目创建结果
        for (Map.Entry<Long, ContestQuestion> entry : questionMap.entrySet()) {
            Long questionId = entry.getKey();
            ContestQuestion contestQuestion = entry.getValue();
            Question question = questionDetailMap.get(questionId);

            ACMProblemResult result = new ACMProblemResult();
            result.setQuestionId(questionId);
            result.setTitleAlias(generateTitleAlias(contestQuestion.getSortOrder()));
            result.setTitle(question != null ? question.getTitle() : "");

            List<ContestSubmission> questionSubmissions = submissionsByQuestion.get(questionId);
            if (questionSubmissions == null || questionSubmissions.isEmpty()) {
                // 未提交
                result.setStatus(0);
                result.setStatusName("未提交");
                result.setScore(0);
                result.setSubmitCount(0);
                result.setAcceptCount(0);
                result.setWrongSubmitCount(0);
                result.setSubmissionRecords(new ArrayList<>());
            } else {
                // 有提交记录
                buildProblemResultFromSubmissions(result, questionSubmissions, contestStartTime);
            }

            results.add(result);
        }

        return results;
    }

    private void buildProblemResultFromSubmissions(ACMProblemResult result,
                                                  List<ContestSubmission> submissions,
                                                  Date contestStartTime) {
        result.setSubmitCount(submissions.size());

        // 找到最高分提交
        submissions.stream()
                .max(Comparator.comparingInt(ContestSubmission::getScore)).ifPresent(bestSubmission -> result.setScore(bestSubmission.getScore()));

        // 统计通过次数、错误次数和首次通过时间
        int acceptCount = 0;
        int totalWrongCount = 0; // 总错误次数（用于显示）
        int penaltyWrongCount = 0; // 计算罚时的错误次数（仅首次通过前）
        Date firstAcceptTime = null;

        // 按时间顺序处理提交，确保计算正确的罚时
        submissions.sort(Comparator.comparing(ContestSubmission::getSubmitTime));
        
        boolean hasAccepted = false;
        for (ContestSubmission submission : submissions) {
            if (submission.getScore() > 0) {
                acceptCount++;
                if (!hasAccepted) {
                    // 这是第一次通过
                    firstAcceptTime = submission.getSubmitTime();
                    hasAccepted = true;
                }
            } else {
                totalWrongCount++;
                // 只有在首次通过之前的错误提交才计入罚时
                if (!hasAccepted) {
                    penaltyWrongCount++;
                }
            }
        }

        result.setAcceptCount(acceptCount);
        result.setWrongSubmitCount(totalWrongCount);
        result.setFirstAcceptTime(firstAcceptTime);
        result.setLastSubmitTime(submissions.get(submissions.size() - 1).getSubmitTime());

        // 设置状态
        if (acceptCount > 0) {
            result.setStatus(2);
            result.setStatusName("已通过");
            result.setIsFirstAccept(true);

            // 计算总用时（从比赛开始到首次通过）
            if (firstAcceptTime != null) {
                long timeMinutes = (firstAcceptTime.getTime() - contestStartTime.getTime()) / 60000;
                result.setTotalTime((int) timeMinutes);

                // 计算罚时（ACM规则：仅首次通过前的错误提交，每次增加20分钟）
                result.setPenaltyTime(penaltyWrongCount * ContestConstant.DEFAULT_PENALTY_TIME);
            }
        } else {
            result.setStatus(1);
            result.setStatusName("已提交未通过");
            result.setIsFirstAccept(false);
            result.setTotalTime(0); // 未通过题目不计入总用时
            // ACM规则：即使未通过，也要显示罚时（让参赛者看到已承受的罚时）
            result.setPenaltyTime(penaltyWrongCount * ContestConstant.DEFAULT_PENALTY_TIME);
        }

        // 构建提交记录
        List<ACMSubmissionRecord> records = submissions.stream()
            .map(submission -> convertToSubmissionRecord(submission, contestStartTime))
            .collect(Collectors.toList());
        result.setSubmissionRecords(records);
    }

    private ACMSubmissionRecord convertToSubmissionRecord(ContestSubmission submission, Date contestStartTime) {
        ACMSubmissionRecord record = new ACMSubmissionRecord();
        record.setSubmissionId(submission.getId());
        record.setSubmitTime(submission.getSubmitTime());
        record.setLanguage(submission.getLanguage());
        record.setStatus(submission.getStatus());
        record.setScore(submission.getScore());
        record.setJudgeInfo(submission.getJudgeInfo());
        record.setIsAccepted(submission.getScore() > 0);

        // 解析判题信息获取时间和内存
        if (submission.getJudgeInfo() != null) {
            try {
                ObjectMapper mapper = new ObjectMapper();
                Map<String, Object> judgeInfo = mapper.readValue(submission.getJudgeInfo(), Map.class);
                record.setTimeUsed(judgeInfo.get("time") != null ? Long.valueOf(judgeInfo.get("time").toString()) : 0L);
                record.setMemoryUsed(judgeInfo.get("memory") != null ? Long.valueOf(judgeInfo.get("memory").toString()) : 0L);
            } catch (Exception e) {
                record.setTimeUsed(0L);
                record.setMemoryUsed(0L);
            }
        }

        // 设置状态名称
        switch (submission.getStatus()) {
            case 0:
                record.setStatusName("待判题");
                break;
            case 1:
                record.setStatusName("判题中");
                break;
            case 2:
                record.setStatusName("通过");
                break;
            case 3:
                record.setStatusName("失败");
                break;
            default:
                record.setStatusName("未知");
                break;
        }

        // 计算从比赛开始到提交的时间
        long timeFromStart = (submission.getSubmitTime().getTime() - contestStartTime.getTime()) / 60000;
        record.setTimeFromStart((int) timeFromStart);

        return record;
    }

    private String generateTitleAlias(Integer sortOrder) {
        if (sortOrder == null || sortOrder < 0) {
            return "A";
        }

        // 生成A, B, C, D... 的别名
        return String.valueOf((char) ('A' + sortOrder - 1));
    }

    @Override
    public boolean updateUserRanking(Long contestId, Long userId, Long questionId, Integer score) {
        try {
            // 重新计算用户排名
            ContestRanking userRanking = calculateUserRanking(contestId, userId);

            // 查找现有排名记录
            ContestRanking existingRanking = this.getOne(
                new QueryWrapper<ContestRanking>()
                    .eq("contestId", contestId)
                    .eq("userId", userId)
                    .eq("isVirtual", 0)
                    .eq("isDelete", 0)
            );

            if (existingRanking != null) {
                // 更新现有记录
                existingRanking.setTotalScore(userRanking.getTotalScore());
                existingRanking.setTotalTime(userRanking.getTotalTime());
                existingRanking.setSolvedCount(userRanking.getSolvedCount());
                existingRanking.setLastSubmitTime(userRanking.getLastSubmitTime());
                existingRanking.setUpdateTime(new Date());
                this.updateById(existingRanking);
            } else {
                // 创建新记录
                userRanking.setUserId(userId);
                userRanking.setIsVirtual(0); // 默认正式参赛
                this.save(userRanking);
            }

            // 注意：排名位置(rank)由定时任务统一更新，这里不更新避免性能问题
            // 但需要确保罚时等信息能及时反映在前端显示中
            
            log.info("用户排名更新成功，contestId: {}, userId: {}, totalScore: {}, totalTime: {}, solvedCount: {}", 
                    contestId, userId, userRanking.getTotalScore(), userRanking.getTotalTime(), userRanking.getSolvedCount());
            return true;

        } catch (Exception e) {
            log.error("更新用户排名失败，contestId: {}, userId: {}, questionId: {}, score: {}",
                    contestId, userId, questionId, score, e);
            return false;
        }
    }

    // ========== OI Contest Ranking Methods ==========

    @Override
    public List<OIContestRankingVO> getOIRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);
        return getOIRankingInternal(contestId, page, size, null);
    }

    @Override
    public List<OIContestRankingVO> getOIOfficialRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);
        return getOIRankingInternal(contestId, page, size, 0);
    }

    @Override
    public List<OIContestRankingVO> getOIVirtualRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);
        return getOIRankingInternal(contestId, page, size, 1);
    }

    private List<OIContestRankingVO> getOIRankingInternal(Long contestId, int page, int size, Integer isVirtual) {
        Page<ContestRanking> rankingPage = new Page<>(page, size);
        QueryWrapper<ContestRanking> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("isDelete", 0);

        if (isVirtual != null) {
            queryWrapper.eq("isVirtual", isVirtual);
        }

        // OI赛制按总分降序，分数相同按提交时间升序
        queryWrapper.orderByDesc("totalScore")
                    .orderByAsc("lastSubmitTime");

        Page<ContestRanking> resultPage = this.page(rankingPage, queryWrapper);
        return convertToOIVOList(resultPage.getRecords(), contestId);
    }

    private List<OIContestRankingVO> convertToOIVOList(List<ContestRanking> rankings, Long contestId) {
        if (rankings == null || rankings.isEmpty()) {
            return new ArrayList<>();
        }

        // 获取比赛题目信息
        List<ContestQuestion> contestQuestions = contestQuestionService.list(
            new QueryWrapper<ContestQuestion>()
                .eq("contestId", contestId)
                .eq("isDelete", 0)
                .orderByAsc("sortOrder")
        );

        Map<Long, ContestQuestion> questionMap = contestQuestions.stream()
            .collect(Collectors.toMap(ContestQuestion::getQuestionId, q -> q));

        // 获取题目详细信息
        List<Long> questionIds = contestQuestions.stream()
            .map(ContestQuestion::getQuestionId)
            .collect(Collectors.toList());

        Map<Long, Question> questionDetailMap = new HashMap<>();
        if (!questionIds.isEmpty()) {
            List<Question> questions = questionService.listByIds(questionIds);
            questionDetailMap = questions.stream()
                .collect(Collectors.toMap(Question::getId, q -> q));
        }

        // 获取比赛信息用于计算时间
        Contest contest = contestService.getById(contestId);
        Date contestStartTime = contest != null ? contest.getStartTime() : new Date();

        List<OIContestRankingVO> result = new ArrayList<>();
        for (ContestRanking ranking : rankings) {
            OIContestRankingVO vo = convertToOIVO(ranking, contestId, questionMap, questionDetailMap, contestStartTime);
            result.add(vo);
        }

        return result;
    }

    private OIContestRankingVO convertToOIVO(ContestRanking ranking, Long contestId,
                                            Map<Long, ContestQuestion> questionMap,
                                            Map<Long, Question> questionDetailMap,
                                            Date contestStartTime) {
        OIContestRankingVO vo = new OIContestRankingVO();
        vo.setUserId(ranking.getUserId());
        vo.setRank(ranking.getRank());
        vo.setTotalScore(ranking.getTotalScore());
        vo.setTotalTime(ranking.getTotalTime());
        vo.setLastSubmitTime(ranking.getLastSubmitTime());
        vo.setParticipationType(ranking.getIsVirtual());
        vo.setParticipationTypeName(ranking.getIsVirtual() == 1 ? "虚拟参赛" : "正式参赛");
        vo.setIsVirtualRank(ranking.getIsVirtual() == 1);

        // 获取用户信息
        User user = userService.getById(ranking.getUserId());
        if (user != null) {
            vo.setUser(userService.getUserVO(user));
        }

        // 获取用户在比赛中的所有提交
        List<ContestSubmission> submissions = contestSubmissionService.list(
            new QueryWrapper<ContestSubmission>()
                .eq("contestId", contestId)
                .eq("userId", ranking.getUserId())
                .eq("isVirtual", ranking.getIsVirtual())
                .orderByAsc("submitTime")
        );

        vo.setTotalSubmitCount(submissions.size());

        // 计算满分题目数和有分数题目数
        int fullScoreCount = 0;
        int partialScoreCount = 0;
        int totalFullScore = 0;

        // 构建每道题的结果
        List<OIProblemResult> problemResults = buildOIProblemResults(
            submissions, questionMap, questionDetailMap, contestStartTime);
        vo.setProblemResults(problemResults);

        // 统计分数情况
        for (OIProblemResult result : problemResults) {
            totalFullScore += result.getFullScore();
            if (result.getScore() > 0) {
                partialScoreCount++;
                if (result.getScore().equals(result.getFullScore())) {
                    fullScoreCount++;
                }
            }
        }

        vo.setFullScoreCount(fullScoreCount);
        vo.setPartialScoreCount(partialScoreCount);
        vo.setTotalFullScore(totalFullScore);
        vo.setScoreRate(totalFullScore > 0 ? (double) ranking.getTotalScore() / totalFullScore : 0.0);

        return vo;
    }

    private List<OIProblemResult> buildOIProblemResults(List<ContestSubmission> submissions,
                                                       Map<Long, ContestQuestion> questionMap,
                                                       Map<Long, Question> questionDetailMap,
                                                       Date contestStartTime) {
        // 按题目分组
        Map<Long, List<ContestSubmission>> submissionsByQuestion = submissions.stream()
            .collect(Collectors.groupingBy(ContestSubmission::getQuestionId));

        List<OIProblemResult> results = new ArrayList<>();

        // 为每道题目创建结果
        for (Map.Entry<Long, ContestQuestion> entry : questionMap.entrySet()) {
            Long questionId = entry.getKey();
            ContestQuestion contestQuestion = entry.getValue();
            Question question = questionDetailMap.get(questionId);

            OIProblemResult result = new OIProblemResult();
            result.setQuestionId(questionId);
            result.setTitleAlias(generateTitleAlias(contestQuestion.getSortOrder()));
            result.setTitle(question != null ? question.getTitle() : "");
            result.setFullScore(100); // 默认满分100，可以从题目配置中获取

            List<ContestSubmission> questionSubmissions = submissionsByQuestion.get(questionId);
            if (questionSubmissions == null || questionSubmissions.isEmpty()) {
                // 未提交
                result.setStatus(0);
                result.setStatusName("未提交");
                result.setScore(0);
                result.setSubmitCount(0);
                result.setScoreRate(0.0);
                result.setSubmissionRecords(new ArrayList<>());
            } else {
                // 有提交记录
                buildOIProblemResultFromSubmissions(result, questionSubmissions, contestStartTime);
            }

            results.add(result);
        }

        return results;
    }

    private void buildOIProblemResultFromSubmissions(OIProblemResult result,
                                                    List<ContestSubmission> submissions,
                                                    Date contestStartTime) {
        result.setSubmitCount(submissions.size());

        // 找到最高分提交
        Optional<ContestSubmission> bestSubmissionOpt = submissions.stream()
            .max(Comparator.comparingInt(ContestSubmission::getScore));

        if (bestSubmissionOpt.isPresent()) {
            ContestSubmission bestSubmission = bestSubmissionOpt.get();
            result.setScore(bestSubmission.getScore());
            result.setBestSubmitTime(bestSubmission.getSubmitTime());
            result.setScoreRate((double) bestSubmission.getScore() / result.getFullScore());

            // 检查是否为第一次满分提交
            if (bestSubmission.getScore() >= result.getFullScore()) {
                Optional<ContestSubmission> firstFullScoreSubmission = submissions.stream()
                        .filter(s -> s.getScore() >= result.getFullScore())
                        .min(Comparator.comparing(ContestSubmission::getSubmitTime));
                result.setIsFirstFullScore(firstFullScoreSubmission.isPresent() &&
                        firstFullScoreSubmission.get().getId().equals(bestSubmission.getId()));
            } else {
                result.setIsFirstFullScore(false);
            }

            // 计算总用时（从比赛开始到最高分提交）
            long timeMinutes = (bestSubmission.getSubmitTime().getTime() - contestStartTime.getTime()) / 60000;
            result.setTotalTime((int) timeMinutes);
        } else {
            result.setScore(0);
            result.setScoreRate(0.0);
            result.setIsFirstFullScore(false);
            result.setTotalTime(0);
        }

        result.setLastSubmitTime(submissions.get(submissions.size() - 1).getSubmitTime());

        // 设置状态
        if (result.getScore() >= result.getFullScore()) {
            result.setStatus(2);
            result.setStatusName("满分通过");
        } else if (result.getScore() > 0) {
            result.setStatus(1);
            result.setStatusName("部分分数");
        } else {
            result.setStatus(0);
            result.setStatusName("未获得分数");
        }

        // 构建提交记录
        List<OISubmissionRecord> records = submissions.stream()
            .map(submission -> convertToOISubmissionRecord(submission, contestStartTime))
            .collect(Collectors.toList());

        // 标记最高分提交
        if (bestSubmissionOpt.isPresent()) {
            final Long bestSubmissionId = bestSubmissionOpt.get().getId();
            records.forEach(record -> {
                if (record.getSubmissionId().equals(bestSubmissionId)) {
                    record.setIsBestScore(true);
                } else {
                    record.setIsBestScore(false);
                }
            });

            // 设置最佳提交记录
            OISubmissionRecord bestRecord = records.stream()
                .filter(record -> record.getSubmissionId().equals(bestSubmissionId))
                .findFirst()
                .orElse(null);
            result.setBestSubmission(bestRecord);
        } else {
            // 所有记录都不是最高分
            records.forEach(record -> record.setIsBestScore(false));
        }

        result.setSubmissionRecords(records);
    }

    private OISubmissionRecord convertToOISubmissionRecord(ContestSubmission submission, Date contestStartTime) {
        OISubmissionRecord record = new OISubmissionRecord();
        record.setSubmissionId(submission.getId());
        record.setSubmitTime(submission.getSubmitTime());
        record.setLanguage(submission.getLanguage());
        record.setStatus(submission.getStatus());
        record.setScore(submission.getScore());
        record.setJudgeInfo(submission.getJudgeInfo());
        record.setIsBestScore(false); // 需要在外层逻辑中设置

        // 解析判题信息获取时间、内存和子任务得分
        if (submission.getJudgeInfo() != null) {
            try {
                ObjectMapper mapper = new ObjectMapper();
                Map<String, Object> judgeInfo = mapper.readValue(submission.getJudgeInfo(), Map.class);
                record.setTimeUsed(judgeInfo.get("time") != null ? Long.parseLong(judgeInfo.get("time").toString()) : 0L);
                record.setMemoryUsed(judgeInfo.get("memory") != null ? Long.parseLong(judgeInfo.get("memory").toString()) : 0L);
                record.setJudgeMessage(judgeInfo.get("message") != null ? judgeInfo.get("message").toString() : "");

                // 提取子任务得分详情
                if (judgeInfo.get("subtaskScores") != null) {
                    record.setSubtaskScores(judgeInfo.get("subtaskScores").toString());
                }

                // 计算得分率
                if (record.getFullScore() != null && record.getFullScore() > 0) {
                    record.setScoreRate((double) record.getScore() / record.getFullScore());
                } else {
                    record.setScoreRate(0.0);
                }

            } catch (Exception e) {
                log.warn("解析判题信息失败", e);
                record.setTimeUsed(0L);
                record.setMemoryUsed(0L);
                record.setScoreRate(0.0);
            }
        }

        // 计算从比赛开始到提交的时间（分钟）
        if (contestStartTime != null && record.getSubmitTime() != null) {
            long diffMillis = record.getSubmitTime().getTime() - contestStartTime.getTime();
            record.setTimeFromStart((int) (diffMillis / (60 * 1000))); // 转换为分钟
        } else {
            record.setTimeFromStart(0);
        }

        // 设置状态名称
        switch (submission.getStatus()) {
            case 0:
                record.setStatusName("待判题");
                break;
            case 1:
                record.setStatusName("判题中");
                break;
            case 2:
                record.setStatusName("已完成");
                break;
            case 3:
                record.setStatusName("失败");
                break;
            default:
                record.setStatusName("未知");
                break;
        }

        // 计算从比赛开始到提交的时间
        long timeFromStart = 0;
        if (contestStartTime != null) {
            timeFromStart = (submission.getSubmitTime().getTime() - contestStartTime.getTime()) / 60000;
        }
        record.setTimeFromStart((int) timeFromStart);

        return record;
    }

    // ========== IOI Contest Ranking Methods ==========

    @Override
    public List<IOIContestRankingVO> getIOIRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);
        return getIOIRankingInternal(contestId, page, size, null);
    }

    @Override
    public List<IOIContestRankingVO> getIOIOfficialRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);
        return getIOIRankingInternal(contestId, page, size, 0);
    }

    @Override
    public List<IOIContestRankingVO> getIOIVirtualRanking(Long contestId, int page, int size) {
        // 检查是否存在排名数据，如果没有则生成
        ensureRankingDataExists(contestId);
        return getIOIRankingInternal(contestId, page, size, 1);
    }

    private List<IOIContestRankingVO> getIOIRankingInternal(Long contestId, int page, int size, Integer isVirtual) {
        Page<ContestRanking> rankingPage = new Page<>(page, size);
        QueryWrapper<ContestRanking> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("isDelete", 0);

        if (isVirtual != null) {
            queryWrapper.eq("isVirtual", isVirtual);
        }

        // IOI赛制按总分降序，分数相同按提交时间升序
        queryWrapper.orderByDesc("totalScore")
                    .orderByAsc("lastSubmitTime");

        Page<ContestRanking> resultPage = this.page(rankingPage, queryWrapper);
        return convertToIOIVOList(resultPage.getRecords(), contestId);
    }

    private List<IOIContestRankingVO> convertToIOIVOList(List<ContestRanking> rankings, Long contestId) {
        if (rankings == null || rankings.isEmpty()) {
            return new ArrayList<>();
        }

        // 获取比赛题目信息
        List<ContestQuestion> contestQuestions = contestQuestionService.list(
            new QueryWrapper<ContestQuestion>()
                .eq("contestId", contestId)
                .eq("isDelete", 0)
                .orderByAsc("sortOrder")
        );

        Map<Long, ContestQuestion> questionMap = contestQuestions.stream()
            .collect(Collectors.toMap(ContestQuestion::getQuestionId, q -> q));

        // 获取题目详细信息
        List<Long> questionIds = contestQuestions.stream()
            .map(ContestQuestion::getQuestionId)
            .collect(Collectors.toList());

        Map<Long, Question> questionDetailMap = new HashMap<>();
        if (!questionIds.isEmpty()) {
            List<Question> questions = questionService.listByIds(questionIds);
            questionDetailMap = questions.stream()
                .collect(Collectors.toMap(Question::getId, q -> q));
        }

        // 获取比赛信息用于计算时间
        Contest contest = contestService.getById(contestId);
        Date contestStartTime = contest != null ? contest.getStartTime() : new Date();

        List<IOIContestRankingVO> result = new ArrayList<>();
        for (ContestRanking ranking : rankings) {
            IOIContestRankingVO vo = convertToIOIVO(ranking, contestId, questionMap, questionDetailMap, contestStartTime);
            result.add(vo);
        }

        return result;
    }

    private IOIContestRankingVO convertToIOIVO(ContestRanking ranking, Long contestId,
                                              Map<Long, ContestQuestion> questionMap,
                                              Map<Long, Question> questionDetailMap,
                                              Date contestStartTime) {
        IOIContestRankingVO vo = new IOIContestRankingVO();
        vo.setUserId(ranking.getUserId());
        vo.setRank(ranking.getRank());
        vo.setTotalScore(ranking.getTotalScore());
        vo.setTotalTime(ranking.getTotalTime());
        vo.setLastSubmitTime(ranking.getLastSubmitTime());
        vo.setParticipationType(ranking.getIsVirtual());
        vo.setParticipationTypeName(ranking.getIsVirtual() == 1 ? "虚拟参赛" : "正式参赛");
        vo.setIsVirtualRank(ranking.getIsVirtual() == 1);

        // 获取用户信息
        User user = userService.getById(ranking.getUserId());
        if (user != null) {
            vo.setUser(userService.getUserVO(user));
        }

        // 获取用户在比赛中的所有提交
        List<ContestSubmission> submissions = contestSubmissionService.list(
            new QueryWrapper<ContestSubmission>()
                .eq("contestId", contestId)
                .eq("userId", ranking.getUserId())
                .eq("isVirtual", ranking.getIsVirtual())
                .orderByAsc("submitTime")
        );

        vo.setTotalSubmitCount(submissions.size());

        // 计算满分题目数、有分数题目数和子任务情况
        int fullScoreCount = 0;
        int partialScoreCount = 0;
        int totalFullScore = 0;
        int subtaskCompleteCount = 0;
        int totalSubtaskCount = 0;

        // 构建每道题的结果
        List<IOIProblemResult> problemResults = buildIOIProblemResults(
            submissions, questionMap, questionDetailMap, contestStartTime);
        vo.setProblemResults(problemResults);

        // 统计分数情况
        for (IOIProblemResult result : problemResults) {
            totalFullScore += result.getFullScore();
            if (result.getScore() > 0) {
                partialScoreCount++;
                if (result.getScore().equals(result.getFullScore())) {
                    fullScoreCount++;
                }
            }
            subtaskCompleteCount += result.getCompletedSubtaskCount();
            totalSubtaskCount += result.getTotalSubtaskCount();
        }

        vo.setFullScoreCount(fullScoreCount);
        vo.setPartialScoreCount(partialScoreCount);
        vo.setTotalFullScore(totalFullScore);
        vo.setScoreRate(totalFullScore > 0 ? (double) ranking.getTotalScore() / totalFullScore : 0.0);
        vo.setSubtaskCompleteCount(subtaskCompleteCount);
        vo.setTotalSubtaskCount(totalSubtaskCount);

        return vo;
    }

    private List<IOIProblemResult> buildIOIProblemResults(List<ContestSubmission> submissions,
                                                         Map<Long, ContestQuestion> questionMap,
                                                         Map<Long, Question> questionDetailMap,
                                                         Date contestStartTime) {
        // 按题目分组
        Map<Long, List<ContestSubmission>> submissionsByQuestion = submissions.stream()
            .collect(Collectors.groupingBy(ContestSubmission::getQuestionId));

        List<IOIProblemResult> results = new ArrayList<>();

        // 为每道题目创建结果
        for (Map.Entry<Long, ContestQuestion> entry : questionMap.entrySet()) {
            Long questionId = entry.getKey();
            ContestQuestion contestQuestion = entry.getValue();
            Question question = questionDetailMap.get(questionId);

            IOIProblemResult result = new IOIProblemResult();
            result.setQuestionId(questionId);
            result.setTitleAlias(generateTitleAlias(contestQuestion.getSortOrder()));
            result.setTitle(question != null ? question.getTitle() : "");
            result.setFullScore(100); // 默认满分100，可以从题目配置中获取

            List<ContestSubmission> questionSubmissions = submissionsByQuestion.get(questionId);
            if (questionSubmissions == null || questionSubmissions.isEmpty()) {
                // 未提交
                result.setStatus(0);
                result.setStatusName("未提交");
                result.setScore(0);
                result.setSubmitCount(0);
                result.setScoreRate(0.0);
                result.setCompletedSubtaskCount(0);
                result.setTotalSubtaskCount(5); // 默认5个子任务
                result.setSubmissionRecords(new ArrayList<>());
                result.setSubtaskResults(new HashMap<>());
            } else {
                // 有提交记录
                buildIOIProblemResultFromSubmissions(result, questionSubmissions, contestStartTime);
            }

            results.add(result);
        }

        return results;
    }

    private void buildIOIProblemResultFromSubmissions(IOIProblemResult result,
                                                     List<ContestSubmission> submissions,
                                                     Date contestStartTime) {
        result.setSubmitCount(submissions.size());
        result.setTotalSubtaskCount(5); // 默认5个子任务，可以从题目配置中获取

        // 找到最高分提交
        Optional<ContestSubmission> bestSubmissionOpt = submissions.stream()
            .max(Comparator.comparingInt(ContestSubmission::getScore));

        ContestSubmission bestSubmission = null;
        if (bestSubmissionOpt.isPresent()) {
            bestSubmission = bestSubmissionOpt.get();
            result.setScore(bestSubmission.getScore());
            result.setBestSubmitTime(bestSubmission.getSubmitTime());
            result.setScoreRate((double) bestSubmission.getScore() / result.getFullScore());
            result.setBestSubmission(convertToIOISubmissionRecord(bestSubmission, contestStartTime));

            // 计算总用时（从比赛开始到最高分提交）
            long timeMinutes = (bestSubmission.getSubmitTime().getTime() - contestStartTime.getTime()) / 60000;
            result.setTotalTime((int) timeMinutes);
        } else {
            result.setScore(0);
            result.setScoreRate(0.0);
            result.setTotalTime(0);
        }

        result.setLastSubmitTime(submissions.get(submissions.size() - 1).getSubmitTime());

        // 设置状态和第一次满分标记
        if (result.getScore() >= result.getFullScore()) {
            result.setStatus(2);
            result.setStatusName("满分通过");

            // 检查是否为第一次满分提交
            if (bestSubmission != null) {
                Optional<ContestSubmission> firstFullScoreSubmission = submissions.stream()
                        .filter(s -> s.getScore() >= result.getFullScore())
                        .min(Comparator.comparing(ContestSubmission::getSubmitTime));
                result.setIsFirstFullScore(firstFullScoreSubmission.isPresent() &&
                        firstFullScoreSubmission.get().getId().equals(bestSubmission.getId()));
            } else {
                result.setIsFirstFullScore(false);
            }
        } else if (result.getScore() > 0) {
            result.setStatus(1);
            result.setStatusName("部分分数");
            result.setIsFirstFullScore(false);
        } else {
            result.setStatus(0);
            result.setStatusName("未获得分数");
            result.setIsFirstFullScore(false);
        }

        // 构建子任务结果（从最高分提交的判题信息中解析）
        Map<String, IOIProblemResult.SubtaskResult> subtaskResults = new HashMap<>();
        int completedCount = 0;

        if (bestSubmission != null && bestSubmission.getJudgeInfo() != null) {
            try {
                // 解析判题信息中的子任务得分
                ObjectMapper mapper = new ObjectMapper();
                Map<String, Object> judgeInfo = mapper.readValue(bestSubmission.getJudgeInfo(), Map.class);

                if (judgeInfo.get("subtaskScores") != null) {
                    // 解析子任务得分详情
                    String subtaskScoresJson = judgeInfo.get("subtaskScores").toString();
                    List<Map<String, Object>> subtaskScoresList = mapper.readValue(subtaskScoresJson,
                        new TypeReference<List<Map<String, Object>>>() {});

                    for (Map<String, Object> subtaskData : subtaskScoresList) {
                        IOIProblemResult.SubtaskResult subtaskResult = new IOIProblemResult.SubtaskResult();

                        Integer subtaskNumber = (Integer) subtaskData.get("subtaskNumber");
                        String subtaskName = (String) subtaskData.get("subtaskName");
                        Integer score = (Integer) subtaskData.get("score");
                        Integer fullScore = (Integer) subtaskData.get("fullScore");
                        String status = (String) subtaskData.get("status");

                        subtaskResult.setSubtaskId("subtask" + subtaskNumber);
                        subtaskResult.setSubtaskName(subtaskName != null ? subtaskName : "子任务 " + subtaskNumber);
                        subtaskResult.setFullScore(fullScore != null ? fullScore : 0);
                        subtaskResult.setScore(score != null ? score : 0);

                        if (fullScore != null && fullScore > 0) {
                            subtaskResult.setScoreRate((double) subtaskResult.getScore() / fullScore);
                        } else {
                            subtaskResult.setScoreRate(0.0);
                        }

                        subtaskResult.setIsCompleted("PASSED".equals(status));
                        subtaskResult.setStatus(getSubtaskStatusName(status));

                        if (subtaskResult.getIsCompleted()) {
                            completedCount++;
                        }

                        subtaskResults.put("subtask" + subtaskNumber, subtaskResult);
                    }
                } else {
                    // 如果没有子任务得分信息，创建默认的子任务结果
                    completedCount = createDefaultSubtaskResults(result, subtaskResults, completedCount);
                }

            } catch (Exception e) {
                log.warn("解析子任务得分信息失败，使用默认方式: {}", e.getMessage());
                completedCount = createDefaultSubtaskResults(result, subtaskResults, completedCount);
            }
        } else {
            // 没有提交记录时，创建空的子任务结果
            completedCount = createDefaultSubtaskResults(result, subtaskResults, completedCount);
        }

        result.setSubtaskResults(subtaskResults);
        result.setCompletedSubtaskCount(completedCount);

        // 构建提交记录
        List<IOISubmissionRecord> records = submissions.stream()
            .map(submission -> convertToIOISubmissionRecord(submission, contestStartTime))
            .collect(Collectors.toList());
        result.setSubmissionRecords(records);
    }

    /**
     * 创建默认的子任务结果（当无法解析真实子任务信息时使用）
     */
    private int createDefaultSubtaskResults(IOIProblemResult result,
                                          Map<String, IOIProblemResult.SubtaskResult> subtaskResults,
                                          int completedCount) {
        int count = completedCount;
        for (int i = 1; i <= result.getTotalSubtaskCount(); i++) {
            IOIProblemResult.SubtaskResult subtaskResult = new IOIProblemResult.SubtaskResult();
            subtaskResult.setSubtaskId("subtask" + i);
            subtaskResult.setSubtaskName("子任务 " + i);
            subtaskResult.setFullScore(result.getFullScore() / result.getTotalSubtaskCount());

            // 简单分配分数
            int subtaskScore = result.getScore() * subtaskResult.getFullScore() / result.getFullScore();
            subtaskResult.setScore(subtaskScore);
            subtaskResult.setScoreRate((double) subtaskScore / subtaskResult.getFullScore());
            subtaskResult.setIsCompleted(subtaskScore >= subtaskResult.getFullScore());
            subtaskResult.setStatus(subtaskResult.getIsCompleted() ? "通过" : "部分通过");

            if (subtaskResult.getIsCompleted()) {
                count++;
            }

            subtaskResults.put("subtask" + i, subtaskResult);
        }
        return count;
    }

    /**
     * 获取子任务状态名称
     */
    private String getSubtaskStatusName(String status) {
        if (status == null) {
            return "未知";
        }
        switch (status) {
            case "PASSED":
                return "通过";
            case "PARTIAL":
                return "部分通过";
            case "FAILED":
                return "失败";
            default:
                return status;
        }
    }

    /**
     * 安全地插入排名记录，避免重复键冲突
     */
    private void insertRankingsSafely(List<ContestRanking> rankings) {
        for (ContestRanking ranking : rankings) {
            try {
                // 再次检查是否已经存在（避免并发问题）
                ContestRanking existing = this.getOne(
                    new QueryWrapper<ContestRanking>()
                        .eq("contestId", ranking.getContestId())
                        .eq("userId", ranking.getUserId())
                        .eq("isVirtual", ranking.getIsVirtual())
                        .eq("isDelete", 0)
                );

                if (existing == null) {
                    this.save(ranking);
                } else {
                    // 如果已经存在，则更新
                    existing.setRank(ranking.getRank());
                    existing.setTotalScore(ranking.getTotalScore());
                    existing.setTotalTime(ranking.getTotalTime());
                    existing.setSolvedCount(ranking.getSolvedCount());
                    existing.setLastSubmitTime(ranking.getLastSubmitTime());
                    existing.setUpdateTime(new Date());
                    this.updateById(existing);
                }
            } catch (Exception e) {
                log.warn("插入排名记录失败，可能已经存在，contestId: {}, userId: {}, 错误: {}",
                    ranking.getContestId(), ranking.getUserId(), e.getMessage());
            }
        }
    }

    /**
     * 确保排名数据存在，如果不存在则自动生成
     */
    private void ensureRankingDataExists(Long contestId) {
        if (contestId == null || contestId <= 0) {
            return;
        }

        // 检查是否存在排名数据
        long existingCount = this.count(new QueryWrapper<ContestRanking>()
            .eq("contestId", contestId)
            .eq("isDelete", 0));

        if (existingCount == 0) {
            log.info("排名表为空，自动生成排名数据，contestId: {}", contestId);
            try {
                // 自动生成排名数据
                this.updateAllRankings(contestId);
            } catch (Exception e) {
                log.error("自动生成排名数据失败，contestId: {}", contestId, e);
                // 不抛出异常，让查询继续进行，返回空结果
            }
        }
    }

    /**
     * 获取比赛类型字符串
     */
    private String getContestTypeString(Contest contest) {
        if (contest == null || contest.getType() == null) {
            return "ACM"; // 默认为ACM赛制
        }

        ContestTypeEnum typeEnum = ContestTypeEnum.getByCode(contest.getType());
        if (typeEnum == null) {
            return "ACM"; // 未知类型默认为ACM
        }

        return typeEnum.getText(); // 返回"ACM", "OI", "IOI"
    }

    private IOISubmissionRecord convertToIOISubmissionRecord(ContestSubmission submission, Date contestStartTime) {
        IOISubmissionRecord record = new IOISubmissionRecord();
        record.setSubmissionId(submission.getId());
        record.setSubmitTime(submission.getSubmitTime());
        record.setLanguage(submission.getLanguage());
        record.setStatus(submission.getStatus());
        record.setScore(submission.getScore());
        record.setFullScore(100); // 默认满分，可以从配置获取
        record.setScoreRate((double) submission.getScore() / record.getFullScore());
        record.setJudgeInfo(submission.getJudgeInfo());
        record.setIsBestScore(false); // 需要在外层逻辑中设置

        // 解析判题信息获取时间和内存
        if (submission.getJudgeInfo() != null) {
            try {
                ObjectMapper mapper = new ObjectMapper();
                Map<String, Object> judgeInfo = mapper.readValue(submission.getJudgeInfo(), Map.class);
                record.setTimeUsed(judgeInfo.get("time") != null ? Long.valueOf(judgeInfo.get("time").toString()) : 0L);
                record.setMemoryUsed(judgeInfo.get("memory") != null ? Long.valueOf(judgeInfo.get("memory").toString()) : 0L);
                record.setJudgeMessage(judgeInfo.get("message") != null ? judgeInfo.get("message").toString() : "");
            } catch (Exception e) {
                record.setTimeUsed(0L);
                record.setMemoryUsed(0L);
            }
        }

        // 设置状态名称
        switch (submission.getStatus()) {
            case 0:
                record.setStatusName("待判题");
                break;
            case 1:
                record.setStatusName("判题中");
                break;
            case 2:
                record.setStatusName("已完成");
                break;
            case 3:
                record.setStatusName("失败");
                break;
            default:
                record.setStatusName("未知");
                break;
        }

        // 计算从比赛开始到提交的时间
        long timeFromStart = (submission.getSubmitTime().getTime() - contestStartTime.getTime()) / 60000;
        record.setTimeFromStart((int) timeFromStart);

        // 模拟子任务得分（实际应从判题信息中解析）
        Map<String, Integer> subtaskScores = new HashMap<>();
        Map<String, String> subtaskStatuses = new HashMap<>();
        int completedSubtasks = 0;
        int totalSubtasks = 5; // 默认5个子任务

        for (int i = 1; i <= totalSubtasks; i++) {
            String subtaskKey = "subtask" + i;
            int subtaskScore = submission.getScore() / totalSubtasks;
            subtaskScores.put(subtaskKey, subtaskScore);

            if (subtaskScore > 0) {
                subtaskStatuses.put(subtaskKey, subtaskScore >= 20 ? "通过" : "部分通过");
                if (subtaskScore >= 20) {
                    completedSubtasks++;
                }
            } else {
                subtaskStatuses.put(subtaskKey, "未通过");
            }
        }

        record.setSubtaskScores(subtaskScores);
        record.setSubtaskStatuses(subtaskStatuses);
        record.setCompletedSubtaskCount(completedSubtasks);
        record.setTotalSubtaskCount(totalSubtasks);

        return record;
    }
}
