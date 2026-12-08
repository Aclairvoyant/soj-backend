package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.model.entity.*;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

/** Shared authorization for contest content, standings, submissions and live channels. */
@Service
public class ContestAccessService {
    @Resource @Lazy private ContestService contestService;
    @Resource @Lazy private ContestRegistrationService registrationService;
    @Resource @Lazy private ContestVirtualParticipationService virtualService;
    @Resource private UserService userService;

    public Contest requireContest(Long contestId) {
        Contest contest = contestService.getById(contestId);
        if (contest == null) throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "比赛不存在");
        return contest;
    }
    public boolean canRead(Contest contest, User user) {
        if (contest == null) return false;
        if (Integer.valueOf(1).equals(contest.getIsPublic())) return true;
        if (user == null) return false;
        return contestService.canManageContest(contest, user.getId())
            || registrationService.isRegistered(contest.getId(), user.getId())
            || virtualService.getByContestAndUser(contest.getId(), user.getId()) != null;
    }
    public Contest requireRead(Long contestId, HttpServletRequest request) {
        return requireRead(contestId, userService.getLoginUserPermitNull(request));
    }
    public Contest requireRead(Long contestId, User user) {
        Contest contest = requireContest(contestId);
        if (!canRead(contest, user)) throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "请先报名或验证比赛密码");
        return contest;
    }
}
