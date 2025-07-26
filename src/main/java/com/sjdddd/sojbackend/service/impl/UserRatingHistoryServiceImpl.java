package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.mapper.UserRatingHistoryMapper;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestRating;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.entity.UserRatingHistory;
import com.sjdddd.sojbackend.model.vo.contest.UserRatingHistoryVO;
import com.sjdddd.sojbackend.service.ContestRatingService;
import com.sjdddd.sojbackend.service.ContestService;
import com.sjdddd.sojbackend.service.UserRatingHistoryService;
import com.sjdddd.sojbackend.service.UserService;
import org.springframework.beans.BeanUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用户积分历史服务实现
 */
@Service
public class UserRatingHistoryServiceImpl extends ServiceImpl<UserRatingHistoryMapper, UserRatingHistory>
        implements UserRatingHistoryService {

    @Resource
    private UserService userService;

    @Resource
    private ContestService contestService;

    @Lazy
    private ContestRatingService contestRatingService;

    private static final int INITIAL_RATING = 1500;

    @Override
    public List<UserRatingHistoryVO> getUserRatingHistory(Long userId) {
        QueryWrapper<UserRatingHistory> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", userId)
                .eq("isDelete", 0)
                .orderByDesc("createTime");

        List<UserRatingHistory> histories = this.list(queryWrapper);
        return histories.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    @Override
    public List<UserRatingHistoryVO> getContestRatingHistory(Long contestId) {
        QueryWrapper<UserRatingHistory> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("isDelete", 0)
                .orderByDesc("createTime");

        List<UserRatingHistory> histories = this.list(queryWrapper);
        return histories.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    @Override
    public List<UserRatingHistoryVO> getRecentRatingChanges(Long userId, Integer limit) {
        QueryWrapper<UserRatingHistory> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", userId)
                .eq("isDelete", 0)
                .orderByDesc("createTime");

        if (limit != null && limit > 0) {
            queryWrapper.last("LIMIT " + limit);
        }

        List<UserRatingHistory> histories = this.list(queryWrapper);
        return histories.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    @Override
    public Map<String, Object> getUserRatingStats(Long userId) {
        Map<String, Object> stats = new HashMap<>();

        QueryWrapper<UserRatingHistory> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", userId)
                .eq("isDelete", 0)
                .orderByDesc("createTime");

        List<UserRatingHistory> histories = this.list(queryWrapper);

        if (histories.isEmpty()) {
            stats.put("currentRating", INITIAL_RATING);
            stats.put("maxRating", INITIAL_RATING);
            stats.put("minRating", INITIAL_RATING);
            stats.put("totalContests", 0);
            stats.put("ratingUp", 0);
            stats.put("ratingDown", 0);
            stats.put("maxIncrease", 0);
            stats.put("maxDecrease", 0);
            return stats;
        }

        // 当前积分（最新的记录）
        Integer currentRating = histories.get(0).getNewRating();

        // 最高/最低积分
        Integer maxRating = histories.stream()
                .mapToInt(UserRatingHistory::getNewRating)
                .max()
                .orElse(INITIAL_RATING);
        Integer minRating = histories.stream()
                .mapToInt(UserRatingHistory::getNewRating)
                .min()
                .orElse(INITIAL_RATING);

        // 参加比赛数
        long totalContests = histories.stream()
                .filter(h -> h.getContestId() != null)
                .count();

        // 上升/下降次数
        long ratingUp = histories.stream()
                .filter(h -> h.getRatingChange() > 0)
                .count();
        long ratingDown = histories.stream()
                .filter(h -> h.getRatingChange() < 0)
                .count();

        // 最大上升/下降
        int maxIncrease = histories.stream()
                .mapToInt(UserRatingHistory::getRatingChange)
                .filter(change -> change > 0)
                .max()
                .orElse(0);
        int maxDecrease = histories.stream()
                .mapToInt(UserRatingHistory::getRatingChange)
                .filter(change -> change < 0)
                .min()
                .orElse(0);

        stats.put("currentRating", currentRating);
        stats.put("maxRating", maxRating);
        stats.put("minRating", minRating);
        stats.put("totalContests", totalContests);
        stats.put("ratingUp", ratingUp);
        stats.put("ratingDown", ratingDown);
        stats.put("maxIncrease", maxIncrease);
        stats.put("maxDecrease", Math.abs(maxDecrease));

        return stats;
    }

    @Override
    public boolean addRatingHistory(Long userId, Long contestId, Integer oldRating, Integer newRating, String reason) {
        UserRatingHistory history = new UserRatingHistory();
        history.setUserId(userId);
        history.setContestId(contestId);
        history.setOldRating(oldRating);
        history.setNewRating(newRating);
        history.setRatingChange(newRating - oldRating);
        history.setReason(reason);
        history.setCreateTime(new Date());
        history.setUpdateTime(new Date());
        history.setIsDelete(0);

        return this.save(history);
    }

    @Override
    public Integer getCurrentRating(Long userId) {
        QueryWrapper<UserRatingHistory> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", userId)
                .eq("isDelete", 0)
                .orderByDesc("createTime")
                .last("LIMIT 1");

        UserRatingHistory latestHistory = this.getOne(queryWrapper);
        return latestHistory != null ? latestHistory.getNewRating() : INITIAL_RATING;
    }

    @Override
    public List<UserRatingHistory> getRatingTrend(Long userId, Integer limit) {
        QueryWrapper<UserRatingHistory> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", userId)
                .eq("isDelete", 0)
                .orderByDesc("createTime");

        if (limit != null && limit > 0) {
            queryWrapper.last("LIMIT " + limit);
        }

        return this.list(queryWrapper);
    }

    /**
     * 转换为VO对象
     */
    private UserRatingHistoryVO convertToVO(UserRatingHistory history) {
        if (history == null) {
            return null;
        }

        UserRatingHistoryVO vo = new UserRatingHistoryVO();
        BeanUtils.copyProperties(history, vo);

        // 获取用户信息
        if (history.getUserId() != null) {
            User user = userService.getById(history.getUserId());
            if (user != null) {
                vo.setUserName(user.getUserName());
                vo.setUserAvatar(user.getUserAvatar());
            } else {
                vo.setUserName("未知用户");
                vo.setUserAvatar("");
            }
        }

        // 获取比赛信息并设置比赛相关字段
        if (history.getContestId() != null && history.getUserId() != null) {
            Contest contest = contestService.getById(history.getContestId());
            if (contest != null) {
                vo.setContestTitle(contest.getTitle());

                // 尝试从比赛积分表获取排名信息
                try {
                    ContestRating contestRating = contestRatingService.getUserContestRating(history.getContestId(), history.getUserId());
                    if (contestRating != null) {
                        vo.setRankInContest(contestRating.getRank());
                        // 从比赛积分表获取总参赛人数（需要查询该比赛的总记录数）
                        List<ContestRating> allRatings = contestRatingService.getContestRatings(history.getContestId());
                        vo.setParticipantsCount(allRatings.size());
                    } else {
                        vo.setRankInContest(null);
                        vo.setParticipantsCount(null);
                    }
                } catch (Exception e) {
                    // 如果获取失败，设置为null
                    vo.setRankInContest(null);
                    vo.setParticipantsCount(null);
                }
            } else {
                vo.setContestTitle("未知比赛");
                vo.setRankInContest(null);
                vo.setParticipantsCount(null);
            }
        } else {
            vo.setRankInContest(null);
            vo.setParticipantsCount(null);
        }

        // 设置积分变化类型和颜色
        Integer ratingChange = history.getRatingChange();
        if (ratingChange != null) {
            if (ratingChange > 0) {
                vo.setChangeType("增加");
                vo.setChangeColor("#00C851"); // 绿色表示增加
            } else if (ratingChange < 0) {
                vo.setChangeType("减少");
                vo.setChangeColor("#FF4444"); // 红色表示减少
            } else {
                vo.setChangeType("无变化");
                vo.setChangeColor("#999999"); // 灰色表示无变化
            }
        } else {
            vo.setChangeType("无变化");
            vo.setChangeColor("#999999");
        }

        return vo;
    }
}
