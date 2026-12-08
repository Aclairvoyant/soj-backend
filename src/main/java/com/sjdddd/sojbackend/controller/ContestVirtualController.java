package com.sjdddd.sojbackend.controller;

import com.sjdddd.sojbackend.annotation.LoginCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.vo.contest.VirtualParticipationVO;
import com.sjdddd.sojbackend.service.ContestVirtualParticipationService;
import com.sjdddd.sojbackend.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 虚拟参赛接口
 */
@RestController
@RequestMapping("/contest/virtual")
@Tag(name = "虚拟参赛接口")
@Slf4j
@CrossOrigin
public class ContestVirtualController {
    @Resource private com.sjdddd.sojbackend.service.ContestAccessService accessService;

    @Resource
    private ContestVirtualParticipationService virtualParticipationService;

    @Resource private com.sjdddd.sojbackend.service.ContestService contestService;

    @Resource
    private UserService userService;

    /**
     * 开始虚拟参赛
     */
    @PostMapping("/start/{contestId}")
    @LoginCheck
    @Operation(summary = "开始虚拟参赛")
    public BaseResponse<VirtualParticipationVO> startVirtualParticipation(@PathVariable Long contestId,
                                                                         @RequestParam(required = false) String password,
                                                                         @RequestParam(required = false) Integer duration,
                                                                         HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        User loginUser = userService.getLoginUser(request);
        
        var contest = accessService.requireContest(contestId);
        if (!contestService.checkContestAccess(contest, password) && !contestService.canManageContest(contest, loginUser.getId()))
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "比赛密码错误");
        // 检查是否可以开始虚拟参赛
        boolean canStart = virtualParticipationService.canStartVirtualParticipation(contestId, loginUser.getId());
        if (!canStart) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "无法开始虚拟参赛");
        }
        
        Long participationId = virtualParticipationService.startVirtualParticipation(contestId, loginUser.getId(), duration);
        
        // 获取虚拟参赛详情
        VirtualParticipationVO participationVO = getVirtualParticipationDetail(contestId, loginUser.getId());
        
        return ResultUtils.success(participationVO);
    }

    /**
     * 结束虚拟参赛
     */
    @PostMapping("/end/{contestId}")
    @LoginCheck
    @Operation(summary = "结束虚拟参赛")
    public BaseResponse<Boolean> endVirtualParticipation(@PathVariable Long contestId,
                                                        HttpServletRequest request) {
        accessService.requireRead(contestId, request);
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        User loginUser = userService.getLoginUser(request);
        
        // 检查是否在虚拟参赛中
        boolean isParticipating = virtualParticipationService.isVirtualParticipating(contestId, loginUser.getId());
        if (!isParticipating) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "未在虚拟参赛中");
        }
        
        boolean result = virtualParticipationService.endVirtualParticipation(contestId, loginUser.getId());
        return ResultUtils.success(result);
    }

    /**
     * 获取虚拟参赛详情
     */
    @GetMapping("/detail/{contestId}")
    @LoginCheck
    @Operation(summary = "获取虚拟参赛详情")
    public BaseResponse<VirtualParticipationVO> getVirtualParticipationDetail(@PathVariable Long contestId,
                                                                             HttpServletRequest request) {
        accessService.requireContest(contestId);
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        User loginUser = userService.getLoginUser(request);
        VirtualParticipationVO participationVO = getVirtualParticipationDetail(contestId, loginUser.getId());
        
        return ResultUtils.success(participationVO);
    }

    /**
     * 获取虚拟参赛列表
     */
    @GetMapping("/list/{contestId}")
    @Operation(summary = "获取虚拟参赛列表")
    public BaseResponse<List<VirtualParticipationVO>> getVirtualParticipationList(@PathVariable Long contestId, HttpServletRequest request) {
        accessService.requireRead(contestId, request);
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        List<VirtualParticipationVO> participationList = virtualParticipationService.getVirtualParticipationList(contestId);
        return ResultUtils.success(participationList);
    }

    /**
     * 获取我的虚拟参赛列表
     */
    @GetMapping("/my/list")
    @LoginCheck
    @Operation(summary = "获取我的虚拟参赛列表")
    public BaseResponse<List<VirtualParticipationVO>> getMyVirtualParticipations(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        List<VirtualParticipationVO> participationList = virtualParticipationService.getUserVirtualParticipations(loginUser.getId());
        return ResultUtils.success(participationList);
    }

    /**
     * 检查虚拟参赛状态
     */
    @GetMapping("/status/{contestId}")
    @LoginCheck
    @Operation(summary = "检查虚拟参赛状态")
    public BaseResponse<Boolean> checkVirtualParticipationStatus(@PathVariable Long contestId,
                                                                HttpServletRequest request) {
        accessService.requireContest(contestId);
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        User loginUser = userService.getLoginUser(request);
        boolean isParticipating = virtualParticipationService.isVirtualParticipating(contestId, loginUser.getId());
        return ResultUtils.success(isParticipating);
    }

    /**
     * 检查是否可以开始虚拟参赛
     */
    @GetMapping("/can-start/{contestId}")
    @LoginCheck
    @Operation(summary = "检查是否可以开始虚拟参赛")
    public BaseResponse<Boolean> canStartVirtualParticipation(@PathVariable Long contestId,
                                                             HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        User loginUser = userService.getLoginUser(request);
        boolean canStart = virtualParticipationService.canStartVirtualParticipation(contestId, loginUser.getId());
        return ResultUtils.success(canStart);
    }

    /**
     * 获取比赛虚拟参赛人数
     */
    @GetMapping("/count/{contestId}")
    @Operation(summary = "获取比赛虚拟参赛人数")
    public BaseResponse<Integer> getVirtualParticipantCount(@PathVariable Long contestId, HttpServletRequest request) {
        accessService.requireRead(contestId, request);
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        int count = virtualParticipationService.getVirtualParticipantCount(contestId);
        return ResultUtils.success(count);
    }

    /**
     * 获取用户虚拟参赛次数
     */
    @GetMapping("/user-count/{userId}")
    @Operation(summary = "获取用户虚拟参赛次数")
    public BaseResponse<Integer> getUserVirtualParticipationCount(@PathVariable Long userId) {
        if (userId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        int count = virtualParticipationService.getUserVirtualParticipationCount(userId);
        return ResultUtils.success(count);
    }

    /**
     * 获取虚拟参赛详情的私有方法
     */
    private VirtualParticipationVO getVirtualParticipationDetail(Long contestId, Long userId) {
        List<VirtualParticipationVO> participationList = virtualParticipationService.getUserVirtualParticipations(userId);
        
        return participationList.stream()
                .filter(participation -> participation.getContestId().equals(contestId))
                .findFirst()
                .orElse(null);
    }
}