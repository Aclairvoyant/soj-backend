package com.sjdddd.sojbackend.controller;

import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.model.dto.emergency.ContestEmergencyNoticeRequest;
import com.sjdddd.sojbackend.model.dto.emergency.MaintenanceNoticeRequest;
import com.sjdddd.sojbackend.model.dto.emergency.ProblemUpdateNoticeRequest;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.service.RealTimePushService;
import com.sjdddd.sojbackend.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Date;
import java.util.Map;

/**
 * 管理员紧急通知控制器
 */
@RestController
@RequestMapping("/admin/emergency")
@Slf4j
public class AdminEmergencyNoticeController {

    @Resource
    private RealTimePushService realTimePushService;

    @Resource
    private UserService userService;

    /**
     * 发送比赛紧急通知
     */
    @PostMapping("/contest/notice")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Boolean> sendContestEmergencyNotice(@RequestBody ContestEmergencyNoticeRequest request,
                                                           HttpServletRequest httpRequest) {
        // 参数验证
        ThrowUtils.throwIf(request.getContestId() == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");
        ThrowUtils.throwIf(StringUtils.isBlank(request.getTitle()), ErrorCode.PARAMS_ERROR, "通知标题不能为空");
        ThrowUtils.throwIf(StringUtils.isBlank(request.getContent()), ErrorCode.PARAMS_ERROR, "通知内容不能为空");

        // 获取当前管理员
        User currentUser = userService.getLoginUser(httpRequest);
        ThrowUtils.throwIf(currentUser == null, ErrorCode.NOT_LOGIN_ERROR);

        // 发送紧急通知
        boolean result = realTimePushService.sendContestEmergencyNotice(
                currentUser.getId(),
                request.getContestId(),
                request.getTitle(),
                request.getContent(),
                request.getPriority()
        );

        return ResultUtils.success(result);
    }

    /**
     * 发送题目修改通知
     */
    @PostMapping("/problem/update")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Boolean> sendProblemUpdateNotice(@RequestBody ProblemUpdateNoticeRequest request,
                                                        HttpServletRequest httpRequest) {
        // 参数验证
        ThrowUtils.throwIf(request.getContestId() == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");
        ThrowUtils.throwIf(request.getQuestionId() == null, ErrorCode.PARAMS_ERROR, "题目ID不能为空");
        ThrowUtils.throwIf(StringUtils.isBlank(request.getTitle()), ErrorCode.PARAMS_ERROR, "通知标题不能为空");
        ThrowUtils.throwIf(StringUtils.isBlank(request.getUpdateContent()), ErrorCode.PARAMS_ERROR, "更新内容不能为空");

        // 获取当前管理员
        User currentUser = userService.getLoginUser(httpRequest);
        ThrowUtils.throwIf(currentUser == null, ErrorCode.NOT_LOGIN_ERROR);

        // 发送题目更新通知
        boolean result = realTimePushService.sendProblemUpdateNotice(
                currentUser.getId(),
                request.getContestId(),
                request.getQuestionId(),
                request.getTitle(),
                request.getUpdateContent(),
                request.getPriority()
        );

        return ResultUtils.success(result);
    }

    /**
     * 发送比赛暂停通知
     */
    @PostMapping("/contest/pause")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Boolean> sendContestPauseNotice(@RequestParam Long contestId,
                                                       @RequestParam String reason,
                                                       HttpServletRequest httpRequest) {
        // 参数验证
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");
        ThrowUtils.throwIf(StringUtils.isBlank(reason), ErrorCode.PARAMS_ERROR, "暂停原因不能为空");

        // 获取当前管理员
        User currentUser = userService.getLoginUser(httpRequest);
        ThrowUtils.throwIf(currentUser == null, ErrorCode.NOT_LOGIN_ERROR);

        // 发送暂停通知
        boolean result = realTimePushService.sendContestPauseNotice(
                currentUser.getId(),
                contestId,
                reason
        );

        return ResultUtils.success(result);
    }

    /**
     * 发送比赛恢复通知
     */
    @PostMapping("/contest/resume")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Boolean> sendContestResumeNotice(@RequestParam Long contestId,
                                                        HttpServletRequest httpRequest) {
        // 参数验证
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        // 获取当前管理员
        User currentUser = userService.getLoginUser(httpRequest);
        ThrowUtils.throwIf(currentUser == null, ErrorCode.NOT_LOGIN_ERROR);

        // 发送恢复通知
        boolean result = realTimePushService.sendContestResumeNotice(
                currentUser.getId(),
                contestId
        );

        return ResultUtils.success(result);
    }

    /**
     * 发送比赛延期通知
     */
    @PostMapping("/contest/extension")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Boolean> sendContestExtensionNotice(@RequestParam Long contestId,
                                                           @RequestParam Date newEndTime,
                                                           @RequestParam String reason,
                                                           HttpServletRequest httpRequest) {
        // 参数验证
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");
        ThrowUtils.throwIf(newEndTime == null, ErrorCode.PARAMS_ERROR, "新结束时间不能为空");
        ThrowUtils.throwIf(StringUtils.isBlank(reason), ErrorCode.PARAMS_ERROR, "延期原因不能为空");

        // 获取当前管理员
        User currentUser = userService.getLoginUser(httpRequest);
        ThrowUtils.throwIf(currentUser == null, ErrorCode.NOT_LOGIN_ERROR);

        // 发送延期通知
        boolean result = realTimePushService.sendContestExtensionNotice(
                currentUser.getId(),
                contestId,
                newEndTime,
                reason
        );

        return ResultUtils.success(result);
    }

    /**
     * 发送系统维护通知
     */
    @PostMapping("/maintenance")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Boolean> sendMaintenanceNotice(@RequestBody MaintenanceNoticeRequest request,
                                                      HttpServletRequest httpRequest) {
        // 参数验证
        ThrowUtils.throwIf(StringUtils.isBlank(request.getTitle()), ErrorCode.PARAMS_ERROR, "维护标题不能为空");
        ThrowUtils.throwIf(StringUtils.isBlank(request.getContent()), ErrorCode.PARAMS_ERROR, "维护内容不能为空");

        // 获取当前管理员
        User currentUser = userService.getLoginUser(httpRequest);
        ThrowUtils.throwIf(currentUser == null, ErrorCode.NOT_LOGIN_ERROR);

        // 发送维护通知
        boolean result = realTimePushService.sendMaintenanceNotice(
                currentUser.getId(),
                request.getTitle(),
                request.getContent(),
                request.getStartTime(),
                request.getEndTime()
        );

        return ResultUtils.success(result);
    }

    /**
     * 获取连接统计信息
     */
    @GetMapping("/stats/connections")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Map<String, Object>> getConnectionStats() {
        Map<String, Object> stats = realTimePushService.getConnectionStats();
        return ResultUtils.success(stats);
    }

    /**
     * 强制断开用户连接
     */
    @PostMapping("/disconnect/{userId}")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Boolean> disconnectUser(@PathVariable Long userId) {
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR, "用户ID不能为空");

        realTimePushService.disconnectUser(userId);
        return ResultUtils.success(true);
    }

    /**
     * 关闭比赛相关连接
     */
    @PostMapping("/contest/{contestId}/close-connections")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<Boolean> closeContestConnections(@PathVariable Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        realTimePushService.closeContestConnections(contestId);
        return ResultUtils.success(true);
    }

    /**
     * 获取在线用户列表
     */
    @GetMapping("/online-users")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<java.util.List<Long>> getOnlineUsers() {
        java.util.List<Long> onlineUsers = realTimePushService.getOnlineUsers();
        return ResultUtils.success(onlineUsers);
    }

    /**
     * 获取比赛在线用户
     */
    @GetMapping("/contest/{contestId}/online-users")
    @AuthCheck(mustRole = "admin")
    public BaseResponse<java.util.List<Long>> getContestOnlineUsers(@PathVariable Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        java.util.List<Long> onlineUsers = realTimePushService.getContestOnlineUsers(contestId);
        return ResultUtils.success(onlineUsers);
    }
}
