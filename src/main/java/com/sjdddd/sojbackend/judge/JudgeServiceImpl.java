package com.sjdddd.sojbackend.judge;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBox;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBoxFactory;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBoxProxy;
import com.sjdddd.sojbackend.judge.codesandbox.DistributedCodeSandBox;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;
import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.judge.strategy.JudgeContext;
import com.sjdddd.sojbackend.model.dto.question.JudgeCase;
import com.sjdddd.sojbackend.model.entity.Question;
import com.sjdddd.sojbackend.model.entity.QuestionSolve;
import com.sjdddd.sojbackend.model.entity.QuestionSubmit;
import com.sjdddd.sojbackend.model.enums.JudgeInfoMessageEnum;
import com.sjdddd.sojbackend.model.enums.QuestionSubmitStatusEnum;
import com.sjdddd.sojbackend.service.QuestionService;
import com.sjdddd.sojbackend.service.QuestionSolveService;
import com.sjdddd.sojbackend.service.QuestionSubmitService;
import com.sjdddd.sojbackend.service.UserCheckinService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 判题服务实现
 * 采用短事务 + 事务外远程沙箱调用 + 异常隔离后置动作，避免长事务占满数据库连接池
 */
@Service
@Slf4j
public class JudgeServiceImpl implements JudgeService {

    @Value("${codesandbox.type:example}")
    private String type;

    @Value("${distributed.judge.enabled:false}")
    private boolean distributedJudgeEnabled;

    @Resource
    private QuestionService questionService;

    @Resource
    private QuestionSubmitService questionSubmitService;

    @Resource
    private JudgeManager judgeManager;

    @Resource
    private QuestionSolveService questionSolveService;

    @Resource
    private UserCheckinService userCheckinService;

    @Resource
    private TransactionTemplate transactionTemplate;

    @Override
    public QuestionSubmit doJudge(Long questionSubmitId) {
        QuestionSubmit questionSubmit = questionSubmitService.getById(questionSubmitId);
        if (questionSubmit == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "提交信息不存在");
        }

        Long questionId = questionSubmit.getQuestionId();
        Question question = questionService.getById(questionId);
        if (question == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "题目信息不存在");
        }

        // A waiting or abandoned attempt can be claimed; all writes are fenced by this owner.
        JudgeLease lease = JudgeLease.newAttempt();
        Boolean claimed = transactionTemplate.execute(status -> questionSubmitService.update(lease.claim(
                new LambdaUpdateWrapper<QuestionSubmit>().eq(QuestionSubmit::getId, questionSubmitId))));
        if (!Boolean.TRUE.equals(claimed)) {
            var current = questionSubmitService.getById(questionSubmitId);
            throw JudgeLease.missedClaim(current == null ? null : current.getStatus());
        }

        try {
        // 2. 事务外执行代码沙箱（避免持有 DB 连接跨网络等待）
        List<JudgeCase> judgeCaseList = JudgeCases.parse(question.getJudgeCase(), ErrorCode.SYSTEM_ERROR);
        List<String> inputList = judgeCaseList.stream()
                .map(JudgeCase::getInput)
                .collect(Collectors.toList());

        com.sjdddd.sojbackend.model.dto.question.JudgeConfig judgeConfig = parseJudgeConfig(question.getJudgeConfig());
        ExecuteCodeRequest executeCodeRequest = ExecuteCodeRequest.builder()
                .code(questionSubmit.getCode())
                .language(questionSubmit.getLanguage())
                .timeLimit(judgeConfig != null ? judgeConfig.getTimeLimit() : null)
                .memoryLimit(judgeConfig != null ? judgeConfig.getMemoryLimit() : null)
                .inputList(inputList)
                .build();

        String sandboxType = distributedJudgeEnabled ? ("distributed-pure".equals(type) ? type : "distributed") : type;
        CodeSandBox codeSandBox = new CodeSandBoxProxy(CodeSandBoxFactory.newInstance(sandboxType));
        log.info("使用 {} 判题模式执行提交ID: {}", distributedJudgeEnabled ? "分布式" : "传统", questionSubmitId);

        ExecuteCodeResponse executeCodeResponse;
        try {
            if (distributedJudgeEnabled && codeSandBox instanceof DistributedCodeSandBox distributedCodeSandBox) {
                executeCodeResponse = distributedCodeSandBox.executeCode(executeCodeRequest, questionSubmitId);
            } else {
                executeCodeResponse = codeSandBox.executeCode(executeCodeRequest);
            }
        } catch (Exception e) {
            log.error("沙箱调用异常，submitId={}", questionSubmitId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "沙箱判题异常: " + e.getMessage());
        }

        if (executeCodeResponse == null || executeCodeResponse.isSystemError()) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "沙箱未返回有效结果");
        }

        // 3. 根据沙箱输出执行判题策略
        JudgeContext judgeContext = new JudgeContext();
        judgeContext.setJudgeInfo(executeCodeResponse.getJudgeInfo());
        judgeContext.setInputList(inputList);
        judgeContext.setOutputList(executeCodeResponse.getOutputList());
        judgeContext.setJudgeCaseList(judgeCaseList);
        judgeContext.setQuestion(question);
        judgeContext.setQuestionSubmit(questionSubmit);

        JudgeInfo judgeInfo = judgeManager.doJudge(judgeContext);

        if (judgeInfo == null || JudgeInfoMessageEnum.SYSTEM_ERROR.getValue().equals(judgeInfo.getMessage()))
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "判题系统错误");
        if (Thread.currentThread().isInterrupted()) throw new BusinessException(ErrorCode.SYSTEM_ERROR, "判题已中断");
        // 4. 短事务持久化最终判题结果
        Integer finalStatus = JudgeInfoMessageEnum.SYSTEM_ERROR.getValue().equals(judgeInfo != null ? judgeInfo.getMessage() : null)
                ? QuestionSubmitStatusEnum.FAIL.getValue()
                : QuestionSubmitStatusEnum.SUCCESS.getValue();

        Boolean updated = transactionTemplate.execute(status -> {
            QuestionSubmit submitUpdate = new QuestionSubmit();
            submitUpdate.setId(questionSubmitId);
            submitUpdate.setStatus(finalStatus);
            submitUpdate.setJudgeInfo(JSONUtil.toJsonStr(judgeInfo));
            boolean won = questionSubmitService.update(submitUpdate, lease.finish(new LambdaUpdateWrapper<QuestionSubmit>()
                    .eq(QuestionSubmit::getId, questionSubmitId)));
            if (won && JudgeInfoMessageEnum.ACCEPTED.getValue().equals(judgeInfo.getMessage())) {
                recordAccepted(questionSubmit, question);
            }
            return won;
        });
        if (!Boolean.TRUE.equals(updated)) {
            throw new DuplicateJudgeException();
        }

        // Optional check-in is separate from the committed verdict and solve statistics.
        if (judgeInfo != null && JudgeInfoMessageEnum.ACCEPTED.getValue().equals(judgeInfo.getMessage())) {
            try {
                userCheckinService.doCheckin(questionSubmit.getUserId());
            } catch (Exception e) {
                log.warn("AC 自动打卡失败: userId={}", questionSubmit.getUserId(), e);
            }
        }

        QuestionSubmit questionSubmitResult = questionSubmitService.getById(questionSubmitId);
        log.info("判题完成: submitId={}, status={}, verdict={}",
                questionSubmitId, finalStatus, judgeInfo != null ? judgeInfo.getMessage() : "unknown");
        return questionSubmitResult;
        } catch (Exception e) {
            if (e instanceof DuplicateJudgeException duplicate) throw duplicate;
            resetForRetry(questionSubmitId, lease);
            if (e instanceof BusinessException business) throw business;
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "判题异常: " + e.getMessage());
        }
    }

    private void resetForRetry(Long id, JudgeLease lease) {
        questionSubmitService.update(lease.finish(new LambdaUpdateWrapper<QuestionSubmit>()
                .eq(QuestionSubmit::getId,id))
                .set(QuestionSubmit::getStatus,0));
    }

    private void recordAccepted(QuestionSubmit submission, Question question) {
        questionSolveService.updateQuestionSolvedCount(question.getId());
        QuestionSolve solve = new QuestionSolve();
        solve.setUserId(submission.getUserId());
        solve.setQuestionId(question.getId());
        solve.setTitle(question.getTitle());
        solve.setTags(question.getTags());
        questionSolveService.createQuestionSolve(solve);
    }

    private com.sjdddd.sojbackend.model.dto.question.JudgeConfig parseJudgeConfig(String judgeConfigStr) {
        if (judgeConfigStr == null || judgeConfigStr.isBlank()) {
            return null;
        }
        try {
            return JSONUtil.toBean(judgeConfigStr, com.sjdddd.sojbackend.model.dto.question.JudgeConfig.class);
        } catch (Exception e) {
            log.warn("解析题目 judgeConfig 失败，回退默认沙箱限制: {}", e.getMessage());
            return null;
        }
    }
}
