package com.sjdddd.sojbackend.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.constant.MqConstant;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.mapper.ContestSubmissionMapper;
import com.sjdddd.sojbackend.model.entity.ContestSubmission;
import com.sjdddd.sojbackend.mq.CodeMqProducer;
import com.sjdddd.sojbackend.service.ContestSubmissionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

import java.util.Date;
import java.util.List;

/**
 * 比赛提交服务实现
 */
@Service
@Slf4j
public class ContestSubmissionServiceImpl extends ServiceImpl<ContestSubmissionMapper, ContestSubmission>
        implements ContestSubmissionService {

    @Resource
    private CodeMqProducer codeMqProducer;

    @Resource
    private com.sjdddd.sojbackend.judge.JudgeTaskLifecycle taskLifecycle;

    @Resource
    private org.springframework.transaction.PlatformTransactionManager transactionManager;

    @Resource private com.sjdddd.sojbackend.service.ContestAccessService accessService;
    @Resource private com.sjdddd.sojbackend.service.ContestRegistrationService registrationService;
    @Resource private com.sjdddd.sojbackend.service.ContestQuestionService questionService;
    @Resource private com.sjdddd.sojbackend.service.ContestVirtualParticipationService virtualService;

    @Override
    @org.springframework.transaction.annotation.Transactional
    public Long submitToContest(Long contestId, Long userId, Long questionId, String language, String code) {
        ThrowUtils.throwIf(contestId == null || userId == null || questionId == null, ErrorCode.PARAMS_ERROR);

        var contest = accessService.requireContest(contestId);
        ThrowUtils.throwIf(questionService.getByContestId(contestId).stream()
                .noneMatch(q -> questionId.equals(q.getQuestionId())), ErrorCode.PARAMS_ERROR, "题目不属于该比赛");
        ThrowUtils.throwIf(com.sjdddd.sojbackend.model.enums.QuestionSubmitLanguageEnum.getEnumByValue(language) == null,
                ErrorCode.PARAMS_ERROR, "不支持的语言");
        ThrowUtils.throwIf(StrUtil.isBlank(code) || code.length() > 100000, ErrorCode.PARAMS_ERROR, "代码为空或过长");
        Date now = new Date();
        var virtual = virtualService.getByContestAndUser(contestId, userId);
        boolean isVirtual = virtual != null && virtualService.isVirtualParticipationValid(contestId, userId, now);
        if (!isVirtual) {
            ThrowUtils.throwIf(!registrationService.isRegistered(contestId, userId), ErrorCode.NO_AUTH_ERROR, "请先报名比赛");
            ThrowUtils.throwIf(now.before(contest.getStartTime()) || !now.before(contest.getEndTime()),
                    ErrorCode.OPERATION_ERROR, "比赛未开始或已结束");
        }
        ContestSubmission submission = new ContestSubmission();
        submission.setContestId(contestId);
        submission.setUserId(userId);
        submission.setQuestionId(questionId);
        submission.setLanguage(language);
        submission.setCode(code);
        submission.setSubmitTime(new Date());
        submission.setStatus(0); // 待判题
        submission.setScore(0);
        submission.setIsVirtual(isVirtual ? 1 : 0);
        if (isVirtual) submission.setVirtualParticipationId(virtual.getId());
        submission.setCreateTime(new Date());
        submission.setUpdateTime(new Date());
        submission.setIsDelete(0);

        boolean saved = this.save(submission);
        ThrowUtils.throwIf(!saved, ErrorCode.OPERATION_ERROR, "提交失败");

        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
            new org.springframework.transaction.support.TransactionSynchronization() {
                @Override public void afterCommit() {
                    // afterCommit 仍绑定原事务资源；后续写入必须使用独立事务。
                    var transaction = new org.springframework.transaction.support.TransactionTemplate(transactionManager);
                    transaction.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                    transaction.executeWithoutResult(status -> taskLifecycle.enqueue(submission.getId(), language, true));
                    try {
                        codeMqProducer.sendMessage(MqConstant.CONTEST_CODE_EXCHANGE_NAME,
                            MqConstant.CONTEST_CODE_ROUTING_KEY, String.valueOf(submission.getId()));
                    } catch (RuntimeException e) {
                        transaction.executeWithoutResult(status -> {
                            ThrowUtils.throwIf(!update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<ContestSubmission>()
                                .eq("id", submission.getId()).eq("status", 0)
                                .set("status", 3).set("judgeInfo", "{\"message\":\"System Error\"}")),
                                ErrorCode.OPERATION_ERROR, "保存消息发布失败状态失败");
                            taskLifecycle.failQueued(submission.getId(), "比赛判题消息发布失败");
                        });
                        log.error("比赛判题消息发布失败 submissionId={}", submission.getId(), e);
                    }
                }
            });

        return submission.getId();
    }

    @Override
    public List<ContestSubmission> getUserSubmissions(Long contestId, Long userId) {
        return this.list(new QueryWrapper<ContestSubmission>()
                .eq("contestId", contestId)
                .eq("userId", userId)
                .eq("isDelete", 0)
                .orderByDesc("submitTime"));
    }

    @Override
    public List<ContestSubmission> getContestSubmissions(Long contestId) {
        return this.list(new QueryWrapper<ContestSubmission>()
                .eq("contestId", contestId)
                .eq("isDelete", 0)
                .orderByDesc("submitTime"));
    }

    @Override
    public List<ContestSubmission> getQuestionSubmissions(Long contestId, Long questionId) {
        return this.list(new QueryWrapper<ContestSubmission>()
                .eq("contestId", contestId)
                .eq("questionId", questionId)
                .eq("isDelete", 0)
                .orderByDesc("submitTime"));
    }

    @Override
    public boolean updateSubmissionStatus(Long submissionId, Integer status, String judgeInfo, Integer score) {
        ContestSubmission submission = this.getById(submissionId);
        if (submission == null) {
            return false;
        }

        submission.setStatus(status);
        submission.setJudgeInfo(judgeInfo);
        submission.setScore(score);
        submission.setUpdateTime(new Date());

        return this.updateById(submission);
    }

    @Override
    public ContestSubmission getUserBestSubmission(Long contestId, Long userId, Long questionId) {
        return this.getOne(new QueryWrapper<ContestSubmission>()
                .eq("contestId", contestId)
                .eq("userId", userId)
                .eq("questionId", questionId)
                .eq("isDelete", 0)
                .orderByDesc("score")
                .orderByAsc("submitTime")
                .last("LIMIT 1"));
    }

    @Override
    public int getSubmissionCount(Long contestId) {
        return (int) this.count(new QueryWrapper<ContestSubmission>()
                .eq("contestId", contestId)
                .eq("isDelete", 0));
    }

    @Override
    public int getUserSubmissionCount(Long contestId, Long userId) {
        return (int) this.count(new QueryWrapper<ContestSubmission>()
                .eq("contestId", contestId)
                .eq("userId", userId)
                .eq("isDelete", 0));
    }

    @Override
    public Page<ContestSubmission> getUserSubmissionsPage(Long contestId, Long userId, Long questionId, Long current, Long size) {
        QueryWrapper<ContestSubmission> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("userId", userId)
                .eq("isDelete", 0);
        
        // 如果指定了题目ID，则过滤特定题目
        if (questionId != null && questionId > 0) {
            queryWrapper.eq("questionId", questionId);
        }
        
        // 按提交时间倒序排列（最新的在前面）
        queryWrapper.orderByDesc("submitTime");
        
        Page<ContestSubmission> page = new Page<>(current, size);
        return this.page(page, queryWrapper);
    }

    @Override
    public Page<ContestSubmission> getAllContestSubmissionsPage(Long contestId, Long questionId, Integer status, String language, Long current, Long size) {
        QueryWrapper<ContestSubmission> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("isDelete", 0);
        
        // 根据题目ID筛选
        if (questionId != null && questionId > 0) {
            queryWrapper.eq("questionId", questionId);
        }
        
        // 根据状态筛选
        if (status != null) {
            queryWrapper.eq("status", status);
        }
        
        // 根据编程语言筛选
        if (StrUtil.isNotBlank(language)) {
            queryWrapper.eq("language", language);
        }
        
        // 按提交时间倒序排列（最新的在前面）
        queryWrapper.orderByDesc("submitTime");
        
        Page<ContestSubmission> page = new Page<>(current, size);
        return this.page(page, queryWrapper);
    }
}
