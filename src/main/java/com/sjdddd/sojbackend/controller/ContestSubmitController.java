package com.sjdddd.sojbackend.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.manager.RedisLimiterManager;
import com.sjdddd.sojbackend.model.dto.questionsubmit.QuestionSubmitAddRequest;
import com.sjdddd.sojbackend.model.entity.ContestSubmission;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.service.ContestSubmissionService;
import com.sjdddd.sojbackend.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 比赛题目提交接口
 */
@RestController
@RequestMapping("/contest/submit")
@Tag(name = "比赛提交接口")
@Slf4j
@CrossOrigin
public class ContestSubmitController {
    @Resource private com.sjdddd.sojbackend.service.ContestAccessService accessService;

    @Resource
    private ContestSubmissionService contestSubmissionService;

    @Resource
    private UserService userService;

    @Resource private com.sjdddd.sojbackend.service.ContestRevealService revealService;

    @Resource
    private RedisLimiterManager redisLimiterManager;

    /**
     * 提交比赛题目
     */
    @PostMapping("/do")
    @Operation(summary = "提交比赛题目")
    public BaseResponse<Long> submitContestQuestion(@RequestBody QuestionSubmitAddRequest submitRequest,
                                                   @RequestParam Long contestId,
                                                   HttpServletRequest request) {
        if (submitRequest == null || submitRequest.getQuestionId() == null || submitRequest.getQuestionId() <= 0 || contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 登录才能提交
        final User loginUser = userService.getLoginUser(request);

        // 限流
        boolean rateLimit = redisLimiterManager.doRateLimit("contest_submit_" + loginUser.getId().toString());
        if (!rateLimit) {
            return ResultUtils.error(ErrorCode.TOO_MANY_REQUEST, "提交过于频繁,请稍后重试");
        }

        Long submissionId = contestSubmissionService.submitToContest(
                contestId,
                loginUser.getId(),
                submitRequest.getQuestionId(),
                submitRequest.getLanguage(),
                submitRequest.getCode()
        );

        return ResultUtils.success(submissionId);
    }

    /**
     * 获取用户在比赛中的提交记录
     */
    @GetMapping("/user/{contestId}")
    @Operation(summary = "获取用户在比赛中的提交记录")
    public BaseResponse<List<ContestSubmission>> getUserSubmissions(@PathVariable Long contestId,
                                                                   HttpServletRequest request) {
        accessService.requireRead(contestId, request);
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        User loginUser = userService.getLoginUser(request);
        List<ContestSubmission> submissions = contestSubmissionService.getUserSubmissions(contestId, loginUser.getId());

        return ResultUtils.success(submissions);
    }

    /**
     * 获取当前登录用户在比赛中的提交记录（分页）
     */
    @GetMapping("/my/{contestId}")
    @Operation(summary = "获取当前登录用户在比赛中的提交记录（分页）")
    public BaseResponse<Page<ContestSubmission>> getMySubmissions(@PathVariable Long contestId,
                                                                 @RequestParam(value = "current", defaultValue = "1") Long current,
                                                                 @RequestParam(value = "size", defaultValue = "10") Long size,
                                                                 @RequestParam(value = "questionId", required = false) Long questionId,
                                                                 HttpServletRequest request) {
        accessService.requireRead(contestId, request);
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        if (current <= 0 || size <= 0 || size > 1000) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "分页参数错误");
        }

        User loginUser = userService.getLoginUser(request);

        Page<ContestSubmission> submissionPage = contestSubmissionService.getUserSubmissionsPage(
                contestId, loginUser.getId(), questionId, current, size);

        return ResultUtils.success(submissionPage);
    }


    /**
     * 获取比赛提交记录（管理员）
     */
    @GetMapping("/contest/{contestId}")
    @Operation(summary = "获取比赛所有提交记录")
    public BaseResponse<List<ContestSubmission>> getContestSubmissions(@PathVariable Long contestId,
                                                                      HttpServletRequest request) {
        accessService.requireRead(contestId, request);
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 检查是否为管理员或比赛创建者
        User loginUser = userService.getLoginUser(request);
        if (!userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }

        List<ContestSubmission> submissions = contestSubmissionService.getContestSubmissions(contestId);
        return ResultUtils.success(submissions);
    }

    /**
     * 分页获取比赛所有提交记录（带权限控制）
     */
    @GetMapping("/all/{contestId}")
    @Operation(summary = "分页获取比赛所有提交记录")
    public BaseResponse<Page<ContestSubmission>> getAllContestSubmissions(@PathVariable Long contestId,
                                                                         @RequestParam(value = "current", defaultValue = "1") Long current,
                                                                         @RequestParam(value = "size", defaultValue = "20") Long size,
                                                                         @RequestParam(value = "questionId", required = false) Long questionId,
                                                                         @RequestParam(value = "status", required = false) Integer status,
                                                                         @RequestParam(value = "language", required = false) String language,
                                                                         @RequestParam(value = "username", required = false) String username,
                                                                         HttpServletRequest request) {
        accessService.requireRead(contestId, request);
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        if (current <= 0 || size <= 0 || size > 1000) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "分页参数错误");
        }

        User loginUser = userService.getLoginUser(request);
        boolean isAdmin = userService.isAdmin(loginUser);

        var query = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ContestSubmission>()
            .eq("contestId", contestId).eq(questionId != null, "questionId", questionId)
            .eq(status != null, "status", status).eq(language != null && !language.isBlank(), "language", language);
        if (username != null && !username.isBlank()) {
            var ids = userService.list(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<User>().like("userName",username))
                .stream().map(User::getId).toList();
            if(ids.isEmpty()) query.eq("userId",-1); else query.in("userId",ids);
        }
        var contest = accessService.requireRead(contestId, request);
        if (revealService.frozen(contest)) {
            var revealed = revealService.revealed(contest);
            query.and(q -> {
                q.eq("isVirtual",1).or().lt("submitTime", com.sjdddd.sojbackend.contest.ContestStandings.freezeTime(contest))
                    .or().eq("userId",loginUser.getId());
                if(!revealed.isEmpty())q.or().in("userId",revealed);
            });
        }
        Page<ContestSubmission> submissionPage = contestSubmissionService.page(new Page<>(current,size), query.orderByDesc("submitTime"));

        // 对于非管理员用户，需要隐藏其他用户的代码
        if (!isAdmin) {
            submissionPage.getRecords().forEach(submission -> {
                // 如果不是当前用户的提交，则隐藏代码
                if (!submission.getUserId().equals(loginUser.getId())) {
                    submission.setCode("***隐藏***");
                }
            });
        }

        return ResultUtils.success(submissionPage);
    }

    /**
     * 获取题目提交记录
     */
    @GetMapping("/question/{contestId}/{questionId}")
    @Operation(summary = "获取题目提交记录")
    public BaseResponse<List<ContestSubmission>> getQuestionSubmissions(@PathVariable Long contestId,
                                                                       @PathVariable Long questionId,
                                                                       HttpServletRequest request) {
        accessService.requireRead(contestId, request);
        if (contestId <= 0 || questionId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 检查是否为管理员或比赛创建者
        User loginUser = userService.getLoginUser(request);
        if (!userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }

        List<ContestSubmission> submissions = contestSubmissionService.getQuestionSubmissions(contestId, questionId);
        return ResultUtils.success(submissions);
    }

    /**
     * 获取提交详情
     */
    @GetMapping("/detail/{submissionId}")
    @Operation(summary = "获取提交详情")
    public BaseResponse<ContestSubmission> getSubmissionDetail(@PathVariable Long submissionId,
                                                              HttpServletRequest request) {
        if (submissionId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        ContestSubmission submission = contestSubmissionService.getById(submissionId);
        ThrowUtils.throwIf(submission == null, ErrorCode.NOT_FOUND_ERROR);
        accessService.requireRead(submission.getContestId(), request);

        // 检查权限：只有提交者本人、管理员或比赛创建者可以查看
        User loginUser = userService.getLoginUser(request);
        if (!submission.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }

        return ResultUtils.success(submission);
    }

    /**
     * 获取用户最佳提交
     */
    @GetMapping("/best/{contestId}/{questionId}")
    @Operation(summary = "获取用户最佳提交")
    public BaseResponse<ContestSubmission> getUserBestSubmission(@PathVariable Long contestId,
                                                               @PathVariable Long questionId,
                                                               HttpServletRequest request) {
        accessService.requireRead(contestId, request);
        if (contestId <= 0 || questionId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        User loginUser = userService.getLoginUser(request);
        ContestSubmission bestSubmission = contestSubmissionService.getUserBestSubmission(
                contestId, loginUser.getId(), questionId);

        return ResultUtils.success(bestSubmission);
    }

    /**
     * 获取比赛提交统计
     */
    @GetMapping("/stats/{contestId}")
    @Operation(summary = "获取比赛提交统计")
    public BaseResponse<Integer> getSubmissionStats(@PathVariable Long contestId, HttpServletRequest request) {
        accessService.requireRead(contestId, request);
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        int count = contestSubmissionService.getSubmissionCount(contestId);
        return ResultUtils.success(count);
    }

    /**
     * 获取用户提交统计
     */
    @GetMapping("/user-stats/{contestId}")
    @Operation(summary = "获取用户提交统计")
    public BaseResponse<Integer> getUserSubmissionStats(@PathVariable Long contestId,
                                                       HttpServletRequest request) {
        accessService.requireRead(contestId, request);
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        User loginUser = userService.getLoginUser(request);
        int count = contestSubmissionService.getUserSubmissionCount(contestId, loginUser.getId());
        return ResultUtils.success(count);
    }
}
