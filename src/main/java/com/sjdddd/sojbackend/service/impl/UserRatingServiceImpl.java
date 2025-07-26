package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.mapper.UserRatingMapper;
import com.sjdddd.sojbackend.model.entity.ContestRanking;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.entity.UserRating;
import com.sjdddd.sojbackend.model.entity.UserRatingHistory;
import com.sjdddd.sojbackend.model.vo.contest.UserRatingVO;
import com.sjdddd.sojbackend.service.ContestRankingService;
import com.sjdddd.sojbackend.service.UserRatingHistoryService;
import com.sjdddd.sojbackend.service.UserRatingService;
import com.sjdddd.sojbackend.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 用户积分服务实现
 */
@Service
@Slf4j
public class UserRatingServiceImpl extends ServiceImpl<UserRatingMapper, UserRating>
        implements UserRatingService {

    @Resource
    private UserService userService;

    @Resource
    private UserRatingHistoryService userRatingHistoryService;

    @Resource
    private ContestRankingService contestRankingService;

    private static final int INITIAL_RATING = 1500;

    @Override
    public UserRating getUserRating(Long userId) {
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR, "用户ID不能为空");

        QueryWrapper<UserRating> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", userId);
        queryWrapper.eq("isDelete", 0);
        return this.getOne(queryWrapper);
    }

    @Override
    public UserRatingVO getUserRatingVO(Long userId) {
        UserRating userRating = getUserRating(userId);
        if (userRating == null) {
            // 如果用户没有积分记录，给予默认值
            userRating = initUserRating(userId);
            log.info("用户 {} 没有积分记录，已初始化为默认积分 {}", userId, INITIAL_RATING);
        }

        UserRatingVO userRatingVO = new UserRatingVO();
        BeanUtils.copyProperties(userRating, userRatingVO);

        // 获取用户信息
        User user = userService.getById(userId);
        if (user != null) {
            userRatingVO.setUser(userService.getUserVO(user));
        }

        // 获取排名
        Integer rank = getUserRatingRank(userId);
        userRatingVO.setRank(rank);
        
        // 设置积分等级和颜色
        userRatingVO.setRatingLevel(getRatingLevel(userRating.getCurrentRating()));
        userRatingVO.setRatingColor(getRatingColor(userRating.getCurrentRating()));
        
        // 获取最近的积分变化
        Integer recentChange = getRecentRatingChange(userId);
        userRatingVO.setRecentChange(recentChange);

        return userRatingVO;
    }

    @Override
    @Transactional
    public UserRating initUserRating(Long userId) {
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR, "用户ID不能为空");

        // 检查是否已存在
        UserRating existingRating = getUserRating(userId);
        if (existingRating != null) {
            return existingRating;
        }

        // 创建新的积分记录
        UserRating userRating = new UserRating();
        userRating.setUserId(userId);
        userRating.setCurrentRating(INITIAL_RATING);
        userRating.setMaxRating(INITIAL_RATING);
        userRating.setContestCount(0);
        userRating.setLastContestTime(new Date());

        boolean result = this.save(userRating);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "初始化用户积分失败");

        return userRating;
    }

    @Override
    @Transactional
    public boolean updateUserRating(Long userId, Integer newRating, Long contestId) {
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR, "用户ID不能为空");
        ThrowUtils.throwIf(newRating == null, ErrorCode.PARAMS_ERROR, "新积分不能为空");

        UserRating userRating = getUserRating(userId);
        if (userRating == null) {
            userRating = initUserRating(userId);
        }

        // 更新积分
        userRating.setCurrentRating(newRating);
        if (newRating > userRating.getMaxRating()) {
            userRating.setMaxRating(newRating);
        }

        // 只有在新比赛时才增加参赛次数
        if (contestId != null) {
            // 检查这个比赛是否已经计入过参赛次数
            QueryWrapper<UserRatingHistory> historyQuery = new QueryWrapper<>();
            historyQuery.eq("userId", userId)
                       .eq("contestId", contestId)
                       .eq("isDelete", 0);
            long existingRecords = userRatingHistoryService.count(historyQuery);

            if (existingRecords == 0) {
                // 这是新比赛，增加参赛次数
                userRating.setContestCount(userRating.getContestCount() + 1);
            }
        }

        userRating.setLastContestTime(new Date());

        return this.updateById(userRating);
    }

    /**
     * 重载方法，用于向后兼容
     */
    @Override
    @Transactional
    public boolean updateUserRating(Long userId, Integer newRating) {
        return updateUserRating(userId, newRating, null);
    }

    @Override
    public Map<Long, Integer> calculateRatingChanges(Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        // 获取比赛排名
        List<ContestRanking> rankings = contestRankingService.calculateRanking(contestId);

        Map<Long, Integer> ratingChanges = new HashMap<>();

        for (int i = 0; i < rankings.size(); i++) {
            ContestRanking ranking = rankings.get(i);
            Long userId = ranking.getUserId();

            // 获取用户当前积分
            UserRating userRating = getUserRating(userId);
            int currentRating = userRating != null ? userRating.getCurrentRating() : INITIAL_RATING;

            // 简单的积分计算逻辑（可以根据需要调整）
            int ratingChange = calculateRatingChange(i + 1, rankings.size(), currentRating);
            int newRating = Math.max(0, currentRating + ratingChange);

            ratingChanges.put(userId, newRating);
        }

        return ratingChanges;
    }

    @Override
    @Transactional
    public boolean batchUpdateRatings(Map<Long, Integer> ratingChanges, Long contestId) {
        ThrowUtils.throwIf(ratingChanges == null || ratingChanges.isEmpty(),
                ErrorCode.PARAMS_ERROR, "积分变化数据不能为空");
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        for (Map.Entry<Long, Integer> entry : ratingChanges.entrySet()) {
            Long userId = entry.getKey();
            Integer newRating = entry.getValue();

            // 获取旧积分
            UserRating userRating = getUserRating(userId);
            int oldRating = userRating != null ? userRating.getCurrentRating() : INITIAL_RATING;

            // 更新积分
            updateUserRating(userId, newRating, contestId);

            // 记录积分历史
            UserRatingHistory history = new UserRatingHistory();
            history.setUserId(userId);
            history.setContestId(contestId);
            history.setOldRating(oldRating);
            history.setNewRating(newRating);
            history.setRatingChange(newRating - oldRating);
            userRatingHistoryService.save(history);
        }

        return true;
    }

    @Override
    public List<UserRatingVO> getRatingLeaderboard(int page, int size) {
        QueryWrapper<UserRating> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("isDelete", 0);
        queryWrapper.orderByDesc("currentRating");
        queryWrapper.orderByAsc("lastContestTime");

        Page<UserRating> userRatingPage = new Page<>(page, size);
        Page<UserRating> resultPage = this.page(userRatingPage, queryWrapper);

        List<UserRatingVO> result = new ArrayList<>();
        int rank = (page - 1) * size + 1;

        for (UserRating userRating : resultPage.getRecords()) {
            UserRatingVO userRatingVO = new UserRatingVO();
            BeanUtils.copyProperties(userRating, userRatingVO);

            // 获取用户信息
            User user = userService.getById(userRating.getUserId());
            if (user != null) {
                userRatingVO.setUser(userService.getUserVO(user));
            }

            // 设置排名
            userRatingVO.setRank(rank++);

            // 设置积分等级和颜色
            userRatingVO.setRatingLevel(getRatingLevel(userRating.getCurrentRating()));
            userRatingVO.setRatingColor(getRatingColor(userRating.getCurrentRating()));

            // 获取最近的积分变化
            Integer recentChange = getRecentRatingChange(userRating.getUserId());
            userRatingVO.setRecentChange(recentChange);

            result.add(userRatingVO);
        }

        return result;
    }

    @Override
    public Integer getUserRatingRank(Long userId) {
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR, "用户ID不能为空");

        UserRating userRating = getUserRating(userId);
        if (userRating == null) {
            return null;
        }

        QueryWrapper<UserRating> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("isDelete", 0);
        queryWrapper.gt("currentRating", userRating.getCurrentRating());

        long count = this.count(queryWrapper);
        return (int) (count + 1);
    }

    @Override
    @Transactional
    public boolean recalculateRating(Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        // 删除原有的积分记录
        deleteContestRating(contestId);

        // 重新计算积分
        Map<Long, Integer> ratingChanges = calculateRatingChanges(contestId);

        // 批量更新积分
        return batchUpdateRatings(ratingChanges, contestId);
    }

    @Override
    @Transactional
    public boolean deleteContestRating(Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        // 删除积分历史记录
        QueryWrapper<UserRatingHistory> historyQueryWrapper = new QueryWrapper<>();
        historyQueryWrapper.eq("contestId", contestId);
        userRatingHistoryService.remove(historyQueryWrapper);

        return true;
    }

    @Override
    public Map<String, Object> getRatingStats() {
        Map<String, Object> stats = new HashMap<>();

        // 总用户数
        QueryWrapper<UserRating> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("isDelete", 0);
        long totalUsers = this.count(queryWrapper);
        stats.put("totalUsers", totalUsers);

        // 平均积分
        QueryWrapper<UserRating> avgQueryWrapper = new QueryWrapper<>();
        avgQueryWrapper.eq("isDelete", 0);
        avgQueryWrapper.select("AVG(currentRating) as avgRating");
        List<Map<String, Object>> avgResult = this.listMaps(avgQueryWrapper);
        if (!avgResult.isEmpty()) {
            stats.put("averageRating", avgResult.get(0).get("avgRating"));
        }

        // 最高积分
        QueryWrapper<UserRating> maxQueryWrapper = new QueryWrapper<>();
        maxQueryWrapper.eq("isDelete", 0);
        maxQueryWrapper.orderByDesc("currentRating");
        maxQueryWrapper.last("LIMIT 1");
        UserRating topUser = this.getOne(maxQueryWrapper);
        if (topUser != null) {
            stats.put("maxRating", topUser.getCurrentRating());
        }

        return stats;
    }

    @Override
    public boolean hasRatingRecord(Long userId) {
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR, "用户ID不能为空");

        QueryWrapper<UserRating> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", userId);
        queryWrapper.eq("isDelete", 0);

        return this.count(queryWrapper) > 0;
    }

    /**
     * 计算积分变化
     */
    private int calculateRatingChange(int rank, int totalParticipants, int currentRating) {
        // 简单的积分计算逻辑
        double expectedScore = 1.0 / (1.0 + Math.pow(10.0, (1500.0 - currentRating) / 400.0));
        double actualScore = Math.max(0.0, 1.0 - (double) (rank - 1) / totalParticipants);

        int k = 32; // K因子
        if (currentRating >= 2400) k = 16;
        else if (currentRating >= 2100) k = 24;

        return (int) Math.round(k * (actualScore - expectedScore));
    }

    /**
     * 根据积分获取等级
     */
    private String getRatingLevel(Integer rating) {
        if (rating == null) {
            return "未定级";
        }

        if (rating >= 3000) {
            return "传奇大师";
        } else if (rating >= 2700) {
            return "超级大师";
        } else if (rating >= 2400) {
            return "大师";
        } else if (rating >= 2100) {
            return "专家";
        } else if (rating >= 1900) {
            return "候选大师";
        } else if (rating >= 1600) {
            return "专业选手";
        } else if (rating >= 1400) {
            return "学生";
        } else if (rating >= 1200) {
            return "学徒";
        } else {
            return "新手";
        }
    }

    /**
     * 根据积分获取颜色
     *     - 传奇大师 (3000+)
     *     - 超级大师 (2700+)
     *     - 大师 (2400+)
     *     - 专家 (2100+)
     *     - 候选大师 (1900+)
     *     - 专业选手 (1600+)
     *     - 学生 (1400+)
     *     - 学徒 (1200+)
     *     - 新手 (<1200)
     */
    private String getRatingColor(Integer rating) {
        if (rating == null) {
            return "#808080"; // 灰色
        }

        if (rating >= 3000) {
            return "#FF0000"; // 红色
        } else if (rating >= 2700) {
            return "#FF8C00"; // 橙红色
        } else if (rating >= 2400) {
            return "#FFA500"; // 橙色
        } else if (rating >= 2100) {
            return "#FFFF00"; // 黄色
        } else if (rating >= 1900) {
            return "#AA00FF"; // 紫色
        } else if (rating >= 1600) {
            return "#0000FF"; // 蓝色
        } else if (rating >= 1400) {
            return "#00FFFF"; // 青色
        } else if (rating >= 1200) {
            return "#008000"; // 绿色
        } else {
            return "#808080"; // 灰色
        }
    }

    /**
     * 获取用户最近的积分变化
     */
    private Integer getRecentRatingChange(Long userId) {
        try {
            List<UserRatingHistory> recentHistory = userRatingHistoryService.getRatingTrend(userId, 1);
            if (!recentHistory.isEmpty()) {
                return recentHistory.get(0).getRatingChange();
            }
        } catch (Exception e) {
            log.warn("获取用户最近积分变化失败: userId={}", userId, e);
        }
        return 0;
    }
}
