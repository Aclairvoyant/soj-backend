package com.sjdddd.sojbackend.controller;

import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.service.UserService;
import com.sjdddd.sojbackend.service.WebSocketService;
import com.sjdddd.sojbackend.websocket.ContestWebSocketHandler;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * WebSocket监控接口
 */
@RestController
@RequestMapping("/websocket")
@Api(tags = "WebSocket监控接口")
@Slf4j
@CrossOrigin
public class WebSocketController {

    @Resource
    private WebSocketService webSocketService;

    @Resource
    private UserService userService;

    /**
     * 获取WebSocket连接统计信息
     */
    @GetMapping("/stats")
    @ApiOperation("获取WebSocket连接统计信息")
    public BaseResponse<Map<String, Object>> getConnectionStats(HttpServletRequest request) {
        // 检查权限：只有管理员可以查看连接统计
        User loginUser = userService.getLoginUser(request);
        if (loginUser != null && !UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限查看连接统计");
        }
        
        Map<String, Object> stats = ContestWebSocketHandler.getConnectionStats();
        return ResultUtils.success(stats);
    }

    /**
     * 获取指定比赛的连接数
     */
    @GetMapping("/contest/{contestId}/count")
    @ApiOperation("获取指定比赛的连接数")
    public BaseResponse<Long> getContestConnectionCount(@PathVariable Long contestId) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        long count = ContestWebSocketHandler.getContestConnectionCount(contestId);
        return ResultUtils.success(count);
    }

    /**
     * 向比赛推送测试消息
     */
    @PostMapping("/contest/{contestId}/test")
    @ApiOperation("向比赛推送测试消息")
    public BaseResponse<Boolean> sendTestMessage(@PathVariable Long contestId,
                                                @RequestBody Map<String, Object> message,
                                                HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        // 检查权限：只有管理员可以发送测试消息
        User loginUser = userService.getLoginUser(request);
        if (!UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限发送测试消息");
        }
        
        ContestWebSocketHandler.pushContestNotification(contestId, message);
        return ResultUtils.success(true);
    }

    /**
     * 关闭指定比赛的所有WebSocket连接
     */
    @PostMapping("/contest/{contestId}/close")
    @ApiOperation("关闭指定比赛的所有WebSocket连接")
    public BaseResponse<Boolean> closeContestConnections(@PathVariable Long contestId,
                                                        HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        // 检查权限：只有管理员可以关闭连接
        User loginUser = userService.getLoginUser(request);
        if (!UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限关闭连接");
        }
        
        ContestWebSocketHandler.closeContestConnections(contestId);
        return ResultUtils.success(true);
    }

    /**
     * 向比赛广播消息
     */
    @PostMapping("/contest/{contestId}/broadcast")
    @ApiOperation("向比赛广播消息")
    public BaseResponse<Boolean> broadcastToContest(@PathVariable Long contestId,
                                                   @RequestBody Map<String, Object> message,
                                                   HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        // 检查权限：只有管理员可以广播消息
        User loginUser = userService.getLoginUser(request);
        if (!UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限广播消息");
        }
        
        ContestWebSocketHandler.pushContestNotification(contestId, message);
        return ResultUtils.success(true);
    }

    /**
     * 推送排名更新
     */
    @PostMapping("/contest/{contestId}/ranking")
    @ApiOperation("推送排名更新")
    public BaseResponse<Boolean> pushRankingUpdate(@PathVariable Long contestId,
                                                  @RequestBody Object ranking,
                                                  HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        // 检查权限：只有管理员可以推送排名更新
        User loginUser = userService.getLoginUser(request);
        if (!UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限推送排名更新");
        }
        
        ContestWebSocketHandler.pushRankingUpdate(contestId, ranking);
        return ResultUtils.success(true);
    }

    /**
     * 推送比赛状态更新
     */
    @PostMapping("/contest/{contestId}/status")
    @ApiOperation("推送比赛状态更新")
    public BaseResponse<Boolean> pushContestStatusUpdate(@PathVariable Long contestId,
                                                        @RequestBody Object status,
                                                        HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        // 检查权限：只有管理员可以推送状态更新
        User loginUser = userService.getLoginUser(request);
        if (!UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限推送状态更新");
        }
        
        ContestWebSocketHandler.pushContestStatusUpdate(contestId, status);
        return ResultUtils.success(true);
    }

    /**
     * 向指定用户推送消息
     */
    @PostMapping("/contest/{contestId}/user/{userId}")
    @ApiOperation("向指定用户推送消息")
    public BaseResponse<Boolean> sendToUser(@PathVariable Long contestId,
                                           @PathVariable Long userId,
                                           @RequestBody Object message,
                                           HttpServletRequest request) {
        if (contestId <= 0 || userId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        // 检查权限：只有管理员可以向用户推送消息
        User loginUser = userService.getLoginUser(request);
        if (!UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限向用户推送消息");
        }
        
        String messageString = com.alibaba.fastjson.JSON.toJSONString(
            ContestWebSocketHandler.createMessage("admin_message", "success", message)
        );
        ContestWebSocketHandler.sendToUser(contestId, userId, messageString);
        return ResultUtils.success(true);
    }
}