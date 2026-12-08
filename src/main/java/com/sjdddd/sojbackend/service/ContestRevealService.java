package com.sjdddd.sojbackend.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.contest.ContestStandings;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.model.entity.*;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

/** Persisted rolling reveal: 0 ordinary, 1 waiting, 2 rolling, 3 revealed. */
@Service
public class ContestRevealService {
    @Resource @Lazy private ContestService contestService;
    @Resource @Lazy private ContestRankingService rankingService;
    @Resource private ContestSubmissionService submissionService;
    public boolean frozen(Contest c) {
        Date now = new Date();
        if (!Integer.valueOf(1).equals(c.getType()) || now.before(c.getStartTime())) return false;
        return now.before(c.getEndTime()) ? !now.before(ContestStandings.freezeTime(c))
            : Integer.valueOf(1).equals(c.getRevealStatus()) || Integer.valueOf(2).equals(c.getRevealStatus());
    }
    public Set<Long> revealed(Contest c) {
        return c.getRevealedUserIds() == null ? new HashSet<>() : new HashSet<>(JSONUtil.toList(c.getRevealedUserIds(), Long.class));
    }
    public Map<String, Object> state(Contest c) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("status", c.getRevealStatus() == null ? 0 : c.getRevealStatus());
        state.put("isFrozen", frozen(c)); state.put("freezeTime", ContestStandings.freezeTime(c));
        state.put("revealedUserIds", revealed(c).stream().map(String::valueOf).toList());
        return state;
    }
    @Transactional
    public Map<String, Object> advance(Long contestId, Long userId, String action) {
        Contest c = contestService.getOne(new QueryWrapper<Contest>().eq("id", contestId).last("FOR UPDATE"));
        ThrowUtils.throwIf(c == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");
        ThrowUtils.throwIf(!contestService.canManageContest(c, userId), ErrorCode.NO_AUTH_ERROR);
        ThrowUtils.throwIf(!Integer.valueOf(1).equals(c.getType()) || new Date().before(c.getEndTime()), ErrorCode.OPERATION_ERROR, "仅已结束的 ACM 比赛可滚榜");
        ThrowUtils.throwIf(submissionService.count(new QueryWrapper<ContestSubmission>().eq("contestId", contestId)
            .eq("isVirtual", 0).in("status", 0, 1)) > 0, ErrorCode.OPERATION_ERROR, "请等待所有正式提交判题完成");
        ThrowUtils.throwIf(Integer.valueOf(3).equals(c.getRevealStatus()), ErrorCode.OPERATION_ERROR, "滚榜已结束");
        Set<Long> revealed = revealed(c);
        if ("start".equals(action)) c.setRevealStatus(2);
        else if ("finish".equals(action)) c.setRevealStatus(3);
        else if ("next".equals(action)) {
            ThrowUtils.throwIf(!Integer.valueOf(2).equals(c.getRevealStatus()), ErrorCode.OPERATION_ERROR, "请先开始滚榜");
            var rows = rankingService.getOfficialRanking(contestId, 1, Integer.MAX_VALUE);
            for (int i = rows.size() - 1; i >= 0; i--) {
                Long next = rows.get(i).getUserId();
                if (revealed.add(next)) break;
            }
            if (revealed.size() >= rows.size()) c.setRevealStatus(3);
        } else ThrowUtils.throwIf(true, ErrorCode.PARAMS_ERROR);
        c.setRevealedUserIds(JSONUtil.toJsonStr(revealed));
        ThrowUtils.throwIf(!contestService.updateById(c), ErrorCode.OPERATION_ERROR, "保存滚榜进度失败");
        return state(c);
    }
}
