package com.sjdddd.sojbackend.controller;

import com.sjdddd.sojbackend.annotation.LoginCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.model.dto.contest.ContestRegisterRequest;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.vo.contest.ContestRegistrationVO;
import com.sjdddd.sojbackend.service.ContestRegistrationService;
import com.sjdddd.sojbackend.service.ContestService;
import com.sjdddd.sojbackend.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Date;
import java.util.List;

/**
 * 比赛报名接口
 */
@RestController
@RequestMapping("/contest/register")
@Tag(name = "比赛报名接口")
@Slf4j
@CrossOrigin
public class ContestRegistrationController {

    @Resource
    private ContestRegistrationService contestRegistrationService;

    @Resource
    private ContestService contestService;

    @Resource
    private UserService userService;

    /**
     * 报名比赛
     */
    @PostMapping("/{contestId}")
    @LoginCheck
    @Operation(summary = "报名比赛")
    public BaseResponse<Boolean> registerContest(@PathVariable Long contestId,
                                                @RequestBody(required = false) ContestRegisterRequest request,
                                                HttpServletRequest httpRequest) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 检查比赛是否存在
        Contest contest = contestService.getById(contestId);
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");

        // 检查比赛访问权限
        String password = request != null ? request.getPassword() : null;
        boolean hasAccess = contestService.checkContestAccess(contest, password);
        ThrowUtils.throwIf(!hasAccess, ErrorCode.NO_AUTH_ERROR, "没有访问权限");

        User loginUser = userService.getLoginUser(httpRequest);

        // 检查是否可以报名
        if (contestRegistrationService.isRegistered(contestId, loginUser.getId())) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "您已报名参加该比赛");
        }

        boolean canRegister = contestRegistrationService.canRegister(contestId, loginUser.getId());
        if (!canRegister) {
            Date now = new Date();
            // 检查报名时间
            if (contest != null && contest.getRegisterEndTime() != null && now.after(contest.getRegisterEndTime())) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "比赛报名时间已结束");
            }
            if (contest != null && contest.getRegisterStartTime() != null && now.before(contest.getRegisterStartTime())) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "比赛报名尚未开始");
            }

            if (contest != null && now.after(contest.getStartTime())) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "比赛已开始，无法报名");
            }
            // 检查报名人数限制
            if (contest != null && contest.getMaxParticipants() != null) {
                int participantCount = contestRegistrationService.getParticipantCount(contestId);
                if (participantCount >= contest.getMaxParticipants()) {
                    throw new BusinessException(ErrorCode.OPERATION_ERROR, "比赛报名人数已满");
                }
            }
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "无法报名该比赛");
        }

        boolean result = contestRegistrationService.registerContest(contestId, loginUser.getId());
        return ResultUtils.success(result);
    }

    /**
     * 取消报名
     */
    @DeleteMapping("/{contestId}")
    @LoginCheck
    @Operation(summary = "取消报名")
    public BaseResponse<Boolean> unregisterContest(@PathVariable Long contestId, HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        User loginUser = userService.getLoginUser(request);

        // 检查是否已报名
        boolean isRegistered = contestRegistrationService.isRegistered(contestId, loginUser.getId());
        ThrowUtils.throwIf(!isRegistered, ErrorCode.OPERATION_ERROR, "未报名该比赛");

        boolean result = contestRegistrationService.unregisterContest(contestId, loginUser.getId());
        return ResultUtils.success(result);
    }

    /**
     * 检查报名状态
     */
    @GetMapping("/{contestId}/status")
    @LoginCheck
    @Operation(summary = "检查报名状态")
    public BaseResponse<Boolean> checkRegistrationStatus(@PathVariable Long contestId, HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        User loginUser = userService.getLoginUser(request);
        boolean isRegistered = contestRegistrationService.isRegistered(contestId, loginUser.getId());
        return ResultUtils.success(isRegistered);
    }

    /**
     * 获取报名列表
     */
    @GetMapping("/{contestId}/list")
    @Operation(summary = "获取比赛报名列表")
    public BaseResponse<List<ContestRegistrationVO>> getRegistrationList(@PathVariable Long contestId, HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 检查权限：只有比赛创建者或管理员可以查看报名列表
        Contest contest = contestService.getById(contestId);
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");

        User loginUser = userService.getLoginUser(request);
        if (loginUser != null) {
            boolean canManage = contestService.canManageContest(contest, loginUser.getId());
            if (!canManage) {
                throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限查看报名列表");
            }
        }

        List<ContestRegistrationVO> registrationList = contestRegistrationService.getRegistrationList(contestId);
        return ResultUtils.success(registrationList);
    }

    /**
     * 获取我报名的比赛
     */
    @GetMapping("/my/list")
    @LoginCheck
    @Operation(summary = "获取我报名的比赛")
    public BaseResponse<List<ContestRegistrationVO>> getMyRegistrations(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        List<ContestRegistrationVO> registrationList = contestRegistrationService.getMyRegistrations(loginUser.getId());
        return ResultUtils.success(registrationList);
    }

    /**
     * 获取比赛报名人数
     */
    @GetMapping("/{contestId}/count")
    @Operation(summary = "获取比赛报名人数")
    public BaseResponse<Integer> getParticipantCount(@PathVariable Long contestId) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        int count = contestRegistrationService.getParticipantCount(contestId);
        return ResultUtils.success(count);
    }

    /**
     * 批量报名
     */
    @PostMapping("/{contestId}/batch")
    @LoginCheck
    @Operation(summary = "批量报名")
    public BaseResponse<Boolean> batchRegister(@PathVariable Long contestId,
                                              @RequestBody List<Long> userIds,
                                              HttpServletRequest request) {
        if (contestId <= 0 || userIds == null || userIds.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 检查权限：只有管理员可以批量报名
        User loginUser = userService.getLoginUser(request);
        if (!userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限进行批量报名");
        }

        boolean result = contestRegistrationService.batchRegister(contestId, userIds);
        return ResultUtils.success(result);
    }
}
