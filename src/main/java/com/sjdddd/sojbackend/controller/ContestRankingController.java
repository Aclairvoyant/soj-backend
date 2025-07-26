package com.sjdddd.sojbackend.controller;

import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.vo.contest.ACMContestRankingVO;
import com.sjdddd.sojbackend.model.vo.contest.ContestRankingVO;
import com.sjdddd.sojbackend.model.vo.contest.IOIContestRankingVO;
import com.sjdddd.sojbackend.model.vo.contest.OIContestRankingVO;
import com.sjdddd.sojbackend.service.ContestRankingService;
import com.sjdddd.sojbackend.service.UserService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 比赛排名接口
 */
@RestController
@RequestMapping("/contest/ranking")
@Api(tags = "比赛排名接口")
@Slf4j
@CrossOrigin
public class ContestRankingController {

    @Resource
    private ContestRankingService contestRankingService;

    @Resource
    private UserService userService;

    /**
     * 获取比赛排名
     */
    @GetMapping("/{contestId}")
    @ApiOperation("获取比赛排名")
    public BaseResponse<List<ContestRankingVO>> getContestRanking(@PathVariable Long contestId,
                                                                  @RequestParam(defaultValue = "1") int page,
                                                                  @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        // 限制页面大小
        if (size > 200) {
            size = 200;
        }
        
        List<ContestRankingVO> ranking = contestRankingService.getContestRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    /**
     * 获取正式参赛排名
     */
    @GetMapping("/official/{contestId}")
    @ApiOperation("获取正式参赛排名")
    public BaseResponse<List<ContestRankingVO>> getOfficialRanking(@PathVariable Long contestId,
                                                                   @RequestParam(defaultValue = "1") int page,
                                                                   @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (size > 200) {
            size = 200;
        }
        
        List<ContestRankingVO> ranking = contestRankingService.getOfficialRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    /**
     * 获取虚拟参赛排名
     */
    @GetMapping("/virtual/{contestId}")
    @ApiOperation("获取虚拟参赛排名")
    public BaseResponse<List<ContestRankingVO>> getVirtualRanking(@PathVariable Long contestId,
                                                                  @RequestParam(defaultValue = "1") int page,
                                                                  @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (size > 200) {
            size = 200;
        }
        
        List<ContestRankingVO> ranking = contestRankingService.getVirtualRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    /**
     * 获取混合排名（正式+虚拟）
     */
    @GetMapping("/mixed/{contestId}")
    @ApiOperation("获取混合排名")
    public BaseResponse<List<ContestRankingVO>> getMixedRanking(@PathVariable Long contestId,
                                                               @RequestParam(defaultValue = "1") int page,
                                                               @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (size > 200) {
            size = 200;
        }
        
        List<ContestRankingVO> ranking = contestRankingService.getMixedRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    /**
     * 获取用户排名
     */
    @GetMapping("/{contestId}/user/{userId}")
    @ApiOperation("获取用户排名")
    public BaseResponse<ContestRankingVO> getUserRanking(@PathVariable Long contestId,
                                                         @PathVariable Long userId) {
        if (contestId <= 0 || userId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        ContestRankingVO ranking = contestRankingService.getUserRanking(contestId, userId);
        return ResultUtils.success(ranking);
    }

    /**
     * 获取我的排名
     */
    @GetMapping("/{contestId}/my")
    @ApiOperation("获取我的排名")
    public BaseResponse<ContestRankingVO> getMyRanking(@PathVariable Long contestId,
                                                       HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        User loginUser = userService.getLoginUser(request);
        ContestRankingVO ranking = contestRankingService.getUserRanking(contestId, loginUser.getId());
        return ResultUtils.success(ranking);
    }

    /**
     * 获取用户排名位置
     */
    @GetMapping("/{contestId}/position/{userId}")
    @ApiOperation("获取用户排名位置")
    public BaseResponse<Integer> getUserRankPosition(@PathVariable Long contestId,
                                                    @PathVariable Long userId) {
        if (contestId <= 0 || userId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        Integer position = contestRankingService.getUserRankPosition(contestId, userId);
        return ResultUtils.success(position);
    }

    /**
     * 更新比赛所有用户排名
     */
    @PostMapping("/update/{contestId}")
    @ApiOperation("更新比赛所有用户排名")
    public BaseResponse<Boolean> updateAllRankings(@PathVariable Long contestId,
                                                   HttpServletRequest request) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        // 检查权限：只有管理员可以手动更新排名
        User loginUser = userService.getLoginUser(request);
        if (!UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限更新排名");
        }
        
        boolean result = contestRankingService.updateAllRankings(contestId);
        return ResultUtils.success(result);
    }

    /**
     * 获取比赛参赛人数
     */
    @GetMapping("/count/{contestId}")
    @ApiOperation("获取比赛参赛人数")
    public BaseResponse<Integer> getParticipantCount(@PathVariable Long contestId) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        int count = contestRankingService.getParticipantCount(contestId);
        return ResultUtils.success(count);
    }

    /**
     * 获取比赛正式参赛人数
     */
    @GetMapping("/official/count/{contestId}")
    @ApiOperation("获取比赛正式参赛人数")
    public BaseResponse<Integer> getOfficialParticipantCount(@PathVariable Long contestId) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        int count = contestRankingService.getOfficialParticipantCount(contestId);
        return ResultUtils.success(count);
    }

    /**
     * 获取比赛虚拟参赛人数
     */
    @GetMapping("/virtual/count/{contestId}")
    @ApiOperation("获取比赛虚拟参赛人数")
    public BaseResponse<Integer> getVirtualParticipantCount(@PathVariable Long contestId) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        int count = contestRankingService.getVirtualParticipantCount(contestId);
        return ResultUtils.success(count);
    }

    /**
     * 检查比赛是否封榜
     */
    @GetMapping("/frozen/check/{contestId}")
    @ApiOperation("检查比赛是否封榜")
    public BaseResponse<Boolean> isFrozen(@PathVariable Long contestId) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        boolean isFrozen = contestRankingService.isFrozen(contestId);
        return ResultUtils.success(isFrozen);
    }

    /**
     * 获取ACM比赛排名（包含详细做题记录和尝试次数）
     */
    @GetMapping("/acm/{contestId}")
    @ApiOperation("获取ACM比赛排名")
    public BaseResponse<List<ACMContestRankingVO>> getACMRanking(@PathVariable Long contestId,
                                                                 @RequestParam(defaultValue = "1") int page,
                                                                 @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        // 限制页面大小
        if (size > 200) {
            size = 200;
        }
        
        List<ACMContestRankingVO> ranking = contestRankingService.getACMRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    /**
     * 获取ACM正式参赛排名（包含详细做题记录和尝试次数）
     */
    @GetMapping("/acm/official/{contestId}")
    @ApiOperation("获取ACM正式参赛排名")
    public BaseResponse<List<ACMContestRankingVO>> getACMOfficialRanking(@PathVariable Long contestId,
                                                                         @RequestParam(defaultValue = "1") int page,
                                                                         @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (size > 200) {
            size = 200;
        }
        
        List<ACMContestRankingVO> ranking = contestRankingService.getACMOfficialRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    /**
     * 获取ACM虚拟参赛排名（包含详细做题记录和尝试次数）
     */
    @GetMapping("/acm/virtual/{contestId}")
    @ApiOperation("获取ACM虚拟参赛排名")
    public BaseResponse<List<ACMContestRankingVO>> getACMVirtualRanking(@PathVariable Long contestId,
                                                                        @RequestParam(defaultValue = "1") int page,
                                                                        @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (size > 200) {
            size = 200;
        }
        
        List<ACMContestRankingVO> ranking = contestRankingService.getACMVirtualRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    /**
     * 获取封榜排名
     */
    @GetMapping("/frozen/{contestId}")
    @ApiOperation("获取封榜排名")
    public BaseResponse<List<ContestRankingVO>> getFrozenRanking(@PathVariable Long contestId,
                                                                @RequestParam(defaultValue = "1") int page,
                                                                @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (size > 200) {
            size = 200;
        }
        
        List<ContestRankingVO> ranking = contestRankingService.getFrozenRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    // ========== OI Contest Ranking Endpoints ==========

    /**
     * 获取OI比赛排名（按总分排序，支持部分分）
     */
    @GetMapping("/oi/{contestId}")
    @ApiOperation("获取OI比赛排名")
    public BaseResponse<List<OIContestRankingVO>> getOIRanking(@PathVariable Long contestId,
                                                              @RequestParam(defaultValue = "1") int page,
                                                              @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (size > 200) {
            size = 200;
        }
        
        List<OIContestRankingVO> ranking = contestRankingService.getOIRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    /**
     * 获取OI正式参赛排名
     */
    @GetMapping("/oi/official/{contestId}")
    @ApiOperation("获取OI正式参赛排名")
    public BaseResponse<List<OIContestRankingVO>> getOIOfficialRanking(@PathVariable Long contestId,
                                                                      @RequestParam(defaultValue = "1") int page,
                                                                      @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (size > 200) {
            size = 200;
        }
        
        List<OIContestRankingVO> ranking = contestRankingService.getOIOfficialRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    /**
     * 获取OI虚拟参赛排名
     */
    @GetMapping("/oi/virtual/{contestId}")
    @ApiOperation("获取OI虚拟参赛排名")
    public BaseResponse<List<OIContestRankingVO>> getOIVirtualRanking(@PathVariable Long contestId,
                                                                     @RequestParam(defaultValue = "1") int page,
                                                                     @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (size > 200) {
            size = 200;
        }
        
        List<OIContestRankingVO> ranking = contestRankingService.getOIVirtualRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    // ========== IOI Contest Ranking Endpoints ==========

    /**
     * 获取IOI比赛排名（支持子任务计分）
     */
    @GetMapping("/ioi/{contestId}")
    @ApiOperation("获取IOI比赛排名")
    public BaseResponse<List<IOIContestRankingVO>> getIOIRanking(@PathVariable Long contestId,
                                                                @RequestParam(defaultValue = "1") int page,
                                                                @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (size > 200) {
            size = 200;
        }
        
        List<IOIContestRankingVO> ranking = contestRankingService.getIOIRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    /**
     * 获取IOI正式参赛排名
     */
    @GetMapping("/ioi/official/{contestId}")
    @ApiOperation("获取IOI正式参赛排名")
    public BaseResponse<List<IOIContestRankingVO>> getIOIOfficialRanking(@PathVariable Long contestId,
                                                                        @RequestParam(defaultValue = "1") int page,
                                                                        @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (size > 200) {
            size = 200;
        }
        
        List<IOIContestRankingVO> ranking = contestRankingService.getIOIOfficialRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }

    /**
     * 获取IOI虚拟参赛排名
     */
    @GetMapping("/ioi/virtual/{contestId}")
    @ApiOperation("获取IOI虚拟参赛排名")
    public BaseResponse<List<IOIContestRankingVO>> getIOIVirtualRanking(@PathVariable Long contestId,
                                                                       @RequestParam(defaultValue = "1") int page,
                                                                       @RequestParam(defaultValue = "50") int size) {
        if (contestId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        
        if (size > 200) {
            size = 200;
        }
        
        List<IOIContestRankingVO> ranking = contestRankingService.getIOIVirtualRanking(contestId, page, size);
        return ResultUtils.success(ranking);
    }
}