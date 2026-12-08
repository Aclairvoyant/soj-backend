package com.sjdddd.sojbackend.controller;

import com.sjdddd.sojbackend.annotation.LoginCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.vo.contest.UserRatingHistoryVO;
import com.sjdddd.sojbackend.model.vo.contest.UserRatingVO;
import com.sjdddd.sojbackend.service.UserRatingHistoryService;
import com.sjdddd.sojbackend.service.UserRatingService;
import com.sjdddd.sojbackend.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * 积分系统接口
 */
@RestController
@RequestMapping("/rating")
@Tag(name = "积分系统接口")
@Slf4j
@CrossOrigin
public class RatingController {

    @Resource
    private UserRatingService userRatingService;

    @Resource
    private UserRatingHistoryService userRatingHistoryService;

    @Resource
    private UserService userService;

    /**
     * 获取用户积分
     */
    @GetMapping("/user/{userId}")
    @Operation(summary = "获取用户积分")
    public BaseResponse<UserRatingVO> getUserRating(@PathVariable Long userId) {
        if (userId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        UserRatingVO ratingVO = userRatingService.getUserRatingVO(userId);
        return ResultUtils.success(ratingVO);
    }

    /**
     * 获取我的积分
     */
    @GetMapping("/my")
    @LoginCheck
    @Operation(summary = "获取我的积分")
    public BaseResponse<UserRatingVO> getMyRating(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        UserRatingVO ratingVO = userRatingService.getUserRatingVO(loginUser.getId());
        return ResultUtils.success(ratingVO);
    }

    /**
     * 获取积分排行榜
     */
    @GetMapping("/leaderboard")
    @Operation(summary = "获取积分排行榜")
    public BaseResponse<List<UserRatingVO>> getRatingLeaderboard(@RequestParam(defaultValue = "1") int page,
                                                                 @RequestParam(defaultValue = "50") int size) {
        // 限制页面大小
        if (size > 100) {
            size = 100;
        }
        
        List<UserRatingVO> leaderboard = userRatingService.getRatingLeaderboard(page, size);
        return ResultUtils.success(leaderboard);
    }

    /**
     * 获取用户积分排名
     */
    @GetMapping("/rank/{userId}")
    @Operation(summary = "获取用户积分排名")
    public BaseResponse<Integer> getUserRatingRank(@PathVariable Long userId) {
        if (userId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        Integer rank = userRatingService.getUserRatingRank(userId);
        return ResultUtils.success(rank);
    }

    /**
     * 获取我的积分排名
     */
    @GetMapping("/my-rank")
    @LoginCheck
    @Operation(summary = "获取我的积分排名")
    public BaseResponse<Integer> getMyRatingRank(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        Integer rank = userRatingService.getUserRatingRank(loginUser.getId());
        return ResultUtils.success(rank);
    }

    /**
     * 获取积分历史
     */
    @GetMapping("/history/{userId}")
    @Operation(summary = "获取用户积分历史")
    public BaseResponse<List<UserRatingHistoryVO>> getRatingHistory(@PathVariable Long userId) {
        if (userId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        List<UserRatingHistoryVO> history = userRatingHistoryService.getUserRatingHistory(userId);
        return ResultUtils.success(history);
    }

    /**
     * 获取我的积分历史
     */
    @GetMapping("/my-history")
    @LoginCheck
    @Operation(summary = "获取我的积分历史")
    public BaseResponse<List<UserRatingHistoryVO>> getMyRatingHistory(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        List<UserRatingHistoryVO> history = userRatingHistoryService.getUserRatingHistory(loginUser.getId());
        return ResultUtils.success(history);
    }

    /**
     * 获取比赛积分历史
     */
    @GetMapping("/contest-history/{contestId}")
    @Operation(summary = "获取比赛积分历史")
    public BaseResponse<List<UserRatingHistoryVO>> getContestRatingHistory(@PathVariable Long contestId) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        List<UserRatingHistoryVO> history = userRatingHistoryService.getContestRatingHistory(contestId);
        return ResultUtils.success(history);
    }

    /**
     * 获取用户最近的积分变化
     */
    @GetMapping("/recent/{userId}")
    @Operation(summary = "获取用户最近的积分变化")
    public BaseResponse<List<UserRatingHistoryVO>> getRecentRatingChanges(@PathVariable Long userId,
                                                                          @RequestParam(defaultValue = "10") int limit) {
        if (userId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (limit > 50) {
            limit = 50;
        }
        
        List<UserRatingHistoryVO> recentChanges = userRatingHistoryService.getRecentRatingChanges(userId, limit);
        return ResultUtils.success(recentChanges);
    }

    /**
     * 获取我最近的积分变化
     */
    @GetMapping("/my-recent")
    @LoginCheck
    @Operation(summary = "获取我最近的积分变化")
    public BaseResponse<List<UserRatingHistoryVO>> getMyRecentRatingChanges(@RequestParam(defaultValue = "10") int limit,
                                                                            HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        
        if (limit > 50) {
            limit = 50;
        }
        
        List<UserRatingHistoryVO> recentChanges = userRatingHistoryService.getRecentRatingChanges(loginUser.getId(), limit);
        return ResultUtils.success(recentChanges);
    }

    /**
     * 重新计算比赛积分
     */
    @PostMapping("/recalculate/{contestId}")
    @Operation(summary = "重新计算比赛积分")
    public BaseResponse<Boolean> recalculateRating(@PathVariable Long contestId,
                                                   HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        // 检查权限：只有管理员可以重新计算积分
        User loginUser = userService.getLoginUser(request);
        if (!userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限重新计算积分");
        }
        
        boolean result = userRatingService.recalculateRating(contestId);
        return ResultUtils.success(result);
    }

    /**
     * 获取积分统计信息
     */
    @GetMapping("/stats")
    @Operation(summary = "获取积分统计信息")
    public BaseResponse<Map<String, Object>> getRatingStats() {
        Map<String, Object> stats = userRatingService.getRatingStats();
        return ResultUtils.success(stats);
    }

    /**
     * 获取用户积分统计
     */
    @GetMapping("/user-stats/{userId}")
    @Operation(summary = "获取用户积分统计")
    public BaseResponse<Map<String, Object>> getUserRatingStats(@PathVariable Long userId) {
        if (userId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        Map<String, Object> stats = userRatingHistoryService.getUserRatingStats(userId);
        return ResultUtils.success(stats);
    }

    /**
     * 获取我的积分统计
     */
    @GetMapping("/my-stats")
    @LoginCheck
    @Operation(summary = "获取我的积分统计")
    public BaseResponse<Map<String, Object>> getMyRatingStats(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        Map<String, Object> stats = userRatingHistoryService.getUserRatingStats(loginUser.getId());
        return ResultUtils.success(stats);
    }

    /**
     * 删除比赛积分记录
     */
    @DeleteMapping("/contest/{contestId}")
    @Operation(summary = "删除比赛积分记录")
    public BaseResponse<Boolean> deleteContestRating(@PathVariable Long contestId,
                                                     HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        // 检查权限：只有管理员可以删除积分记录
        User loginUser = userService.getLoginUser(request);
        if (!userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限删除积分记录");
        }
        
        boolean result = userRatingService.deleteContestRating(contestId);
        return ResultUtils.success(result);
    }
}
