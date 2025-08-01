package com.sjdddd.sojbackend.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.annotation.PermissionCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.DeleteRequest;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.model.dto.contest.ContestAddRequest;
import com.sjdddd.sojbackend.model.dto.contest.ContestQueryRequest;
import com.sjdddd.sojbackend.model.dto.contest.ContestQuestionRequest;
import com.sjdddd.sojbackend.model.dto.contest.ContestUpdateRequest;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.vo.contest.ContestQuestionVO;
import com.sjdddd.sojbackend.model.vo.contest.ContestVO;
import com.sjdddd.sojbackend.service.ContestService;
import com.sjdddd.sojbackend.service.UserService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 比赛接口
 */
@RestController
@RequestMapping("/contest")
@Api(tags = "比赛接口")
@Slf4j
@CrossOrigin
public class ContestController {

    @Resource
    private ContestService contestService;

    @Resource
    private UserService userService;

    /**
     * 创建比赛
     */
    @PostMapping("/add")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @PermissionCheck(permissions = "contest_manage:create")
    @ApiOperation("创建比赛")
    public BaseResponse<Long> addContest(@RequestBody ContestAddRequest contestAddRequest, HttpServletRequest request) {
        if (contestAddRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        Contest contest = new Contest();
        BeanUtils.copyProperties(contestAddRequest, contest);

        // 设置创建者
        User loginUser = userService.getLoginUser(request);
        contest.setCreatorId(loginUser.getId());

        // 提取题目信息
        List<ContestQuestionRequest> questions = contestAddRequest.getQuestions();
        List<Long> questionIds = null;
        List<Integer> questionScores = null;

        if (questions != null && !questions.isEmpty()) {
            questionIds = questions.stream()
                    .map(ContestQuestionRequest::getQuestionId)
                    .collect(Collectors.toList());
            questionScores = questions.stream()
                    .map(ContestQuestionRequest::getScore)
                    .collect(Collectors.toList());
        }

        long contestId = contestService.createContest(contest, questionIds, questionScores);
        return ResultUtils.success(contestId);
    }

    /**
     * 删除比赛
     */
    @PostMapping("/delete")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @PermissionCheck(permissions = "contest_manage:delete")
    @ApiOperation("删除比赛")
    public BaseResponse<Boolean> deleteContest(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        long contestId = deleteRequest.getId();
        Contest contest = contestService.getById(contestId);
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR);

        // 检查权限
        User loginUser = userService.getLoginUser(request);
        if (!contestService.canManageContest(contest, loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }

        boolean result = contestService.deleteContest(contestId);
        return ResultUtils.success(result);
    }

    /**
     * 更新比赛
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @PermissionCheck(permissions = "contest_manage:edit")
    @ApiOperation("更新比赛")
    public BaseResponse<Boolean> updateContest(@RequestBody ContestUpdateRequest contestUpdateRequest, HttpServletRequest request) {
        if (contestUpdateRequest == null || contestUpdateRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        Contest contest = new Contest();
        BeanUtils.copyProperties(contestUpdateRequest, contest);

        // 检查权限
        User loginUser = userService.getLoginUser(request);
        Contest oldContest = contestService.getById(contest.getId());
        if (!contestService.canManageContest(oldContest, loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }

        // 提取题目信息
        List<ContestQuestionRequest> questions = contestUpdateRequest.getQuestions();
        List<Long> questionIds = null;
        List<Integer> questionScores = null;

        if (questions != null && !questions.isEmpty()) {
            questionIds = questions.stream()
                    .map(ContestQuestionRequest::getQuestionId)
                    .collect(Collectors.toList());
            questionScores = questions.stream()
                    .map(ContestQuestionRequest::getScore)
                    .collect(Collectors.toList());
        }

        boolean result = contestService.updateContest(contest, questionIds, questionScores);
        return ResultUtils.success(result);
    }

    /**
     * 根据 id 获取比赛
     */
    @GetMapping("/get/{id}")
    @ApiOperation("根据id获取比赛")
    public BaseResponse<ContestVO> getContestById(@PathVariable Long id, HttpServletRequest request) {
        if (id <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        ContestVO contestVO = contestService.getContestDetail(id, request);
        return ResultUtils.success(contestVO);
    }

    /**
     * 分页获取比赛列表
     */
    @PostMapping("/list/page")
    @ApiOperation("分页获取比赛列表")
    public BaseResponse<Page<ContestVO>> listContestByPage(@RequestBody ContestQueryRequest contestQueryRequest, HttpServletRequest request) {
        long current = contestQueryRequest.getCurrent();
        long size = contestQueryRequest.getPageSize();

        // 限制爬虫
        ThrowUtils.throwIf(size > 50, ErrorCode.PARAMS_ERROR);

        Page<Contest> contestPage = contestService.page(new Page<>(current, size),
                contestService.getQueryWrapper(contestQueryRequest));

        return ResultUtils.success(contestService.getContestVOPage(contestPage, request));
    }

    /**
     * 获取我创建的比赛
     */
    @GetMapping("/my/list")
    @ApiOperation("获取我创建的比赛")
    public BaseResponse<List<ContestVO>> getMyContests(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        List<ContestVO> contestVOList = contestService.getUserCreatedContests(loginUser.getId(), request);
        return ResultUtils.success(contestVOList);
    }

    /**
     * 获取公开比赛列表
     */
    @GetMapping("/public/list")
    @ApiOperation("获取公开比赛列表")
    public BaseResponse<List<ContestVO>> getPublicContests(HttpServletRequest request) {
        List<ContestVO> contestVOList = contestService.getPublicContests(request);
        return ResultUtils.success(contestVOList);
    }

    /**
     * 获取进行中的比赛列表
     */
    @GetMapping("/running/list")
    @ApiOperation("获取进行中的比赛列表")
    public BaseResponse<List<ContestVO>> getRunningContests(HttpServletRequest request) {
        List<ContestVO> contestVOList = contestService.getRunningContests(request);
        return ResultUtils.success(contestVOList);
    }

    /**
     * 获取即将开始的比赛列表
     */
    @GetMapping("/upcoming/list")
    @ApiOperation("获取即将开始的比赛列表")
    public BaseResponse<List<ContestVO>> getUpcomingContests(@RequestParam(defaultValue = "24") Integer hours, HttpServletRequest request) {
        List<ContestVO> contestVOList = contestService.getUpcomingContests(hours, request);
        return ResultUtils.success(contestVOList);
    }

    /**
     * 检查比赛访问权限
     */
    @PostMapping("/access/check")
    @ApiOperation("检查比赛访问权限")
    public BaseResponse<Boolean> checkContestAccess(@RequestParam Long contestId, @RequestParam(required = false) String password) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        Contest contest = contestService.getById(contestId);
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR);

        boolean hasAccess = contestService.checkContestAccess(contest, password);
        return ResultUtils.success(hasAccess);
    }

    /**
     * 更新比赛状态
     */
    @PostMapping("/status/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @PermissionCheck(permissions = "contest_manage:edit")
    @ApiOperation("更新比赛状态")
    public BaseResponse<Boolean> updateContestStatus(@RequestParam Long contestId, @RequestParam Integer status) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        boolean result = contestService.updateContestStatus(contestId, status);
        return ResultUtils.success(result);
    }

    /**
     * 批量更新比赛状态
     */
    @PostMapping("/status/batch-update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @PermissionCheck(permissions = "contest_manage:edit")
    @ApiOperation("批量更新比赛状态")
    public BaseResponse<Boolean> batchUpdateContestStatus(@RequestParam List<Long> contestIds, @RequestParam Integer status) {
        if (contestIds == null || contestIds.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        boolean result = contestService.batchUpdateContestStatus(contestIds, status);
        return ResultUtils.success(result);
    }

    /**
     * 获取比赛统计信息
     */
    @GetMapping("/stats/{id}")
    @ApiOperation("获取比赛统计信息")
    public BaseResponse<ContestVO> getContestStats(@PathVariable Long id, HttpServletRequest request) {
        if (id <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        ContestVO contestVO = contestService.getContestStats(id, request);
        return ResultUtils.success(contestVO);
    }

    /**
     * 获取我的比赛报名列表
     */
    @GetMapping("/my-registrations")
    @ApiOperation("获取我的比赛报名列表")
    public BaseResponse<List<ContestVO>> getMyRegistrations(@RequestParam(defaultValue = "1") int page,
                                                            @RequestParam(defaultValue = "20") int size,
                                                            HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        List<ContestVO> registrations = contestService.getMyRegistrations(loginUser.getId(), page, size);
        return ResultUtils.success(registrations);
    }

    /**
     * 获取比赛题目列表
     */
    @GetMapping("/{contestId}/questions")
    @ApiOperation("获取比赛题目列表")
    public BaseResponse<List<ContestQuestionVO>> getContestQuestions(
            @PathVariable Long contestId, HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 检查比赛是否存在
        Contest contest = contestService.getById(contestId);
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");

        // 检查权限：比赛开始后才能查看题目，或者是管理员/创建者
        User loginUser = userService.getLoginUser(request);
        boolean canView = contestService.canViewContestQuestions(contest, loginUser);
        ThrowUtils.throwIf(!canView, ErrorCode.NO_AUTH_ERROR, "无权限查看比赛题目");

        List<ContestQuestionVO> questions = contestService.getContestQuestions(contestId);
        return ResultUtils.success(questions);
    }

    /**
     * 获取比赛单个题目详情
     */
    @GetMapping("/{contestId}/question/{questionId}")
    @ApiOperation("获取比赛单个题目详情")
    public BaseResponse<ContestQuestionVO> getContestQuestion(
            @PathVariable Long contestId,
            @PathVariable Long questionId,
            HttpServletRequest request) {
        if (contestId <= 0 || questionId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 检查比赛是否存在
        Contest contest = contestService.getById(contestId);
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");

        // 检查权限
        User loginUser = userService.getLoginUser(request);
        boolean canView = contestService.canViewContestQuestions(contest, loginUser);
        ThrowUtils.throwIf(!canView, ErrorCode.NO_AUTH_ERROR, "无权限查看比赛题目");

        ContestQuestionVO question = contestService.getContestQuestion(contestId, questionId);
        ThrowUtils.throwIf(question == null, ErrorCode.NOT_FOUND_ERROR, "题目不存在或不属于该比赛");

        return ResultUtils.success(question);
    }

    /**
     * 获取比赛题目数量
     */
    @GetMapping("/{contestId}/questions/count")
    @ApiOperation("获取比赛题目数量")
    public BaseResponse<Integer> getContestQuestionCount(@PathVariable Long contestId) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 检查比赛是否存在
        Contest contest = contestService.getById(contestId);
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");

        int count = contestService.getContestQuestionCount(contestId);
        return ResultUtils.success(count);
    }

    /**
     * 管理员获取比赛题目列表（包含答案和用例）
     */
    @GetMapping("/{contestId}/questions/admin")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @PermissionCheck(permissions = "contest_manage:view")
    @ApiOperation("管理员获取比赛题目列表")
    public BaseResponse<List<ContestQuestionVO>> getContestQuestionsForAdmin(
            @PathVariable Long contestId) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 检查比赛是否存在
        Contest contest = contestService.getById(contestId);
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");

        List<ContestQuestionVO> questions = contestService.getContestQuestionsForAdmin(contestId);
        return ResultUtils.success(questions);
    }
}
