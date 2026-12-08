package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.mapper.ContestVirtualParticipationMapper;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestRanking;
import com.sjdddd.sojbackend.model.entity.ContestVirtualParticipation;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.vo.contest.VirtualParticipationVO;
import com.sjdddd.sojbackend.model.vo.UserVO;
import com.sjdddd.sojbackend.service.ContestRankingService;
import com.sjdddd.sojbackend.service.ContestRegistrationService;
import com.sjdddd.sojbackend.service.ContestService;
import com.sjdddd.sojbackend.service.ContestVirtualParticipationService;
import com.sjdddd.sojbackend.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 虚拟参赛服务实现
 */
@Service
@Slf4j
public class ContestVirtualParticipationServiceImpl extends ServiceImpl<ContestVirtualParticipationMapper, ContestVirtualParticipation> implements ContestVirtualParticipationService {

    @Resource
    private ContestService contestService;

    @Resource
    private ContestRegistrationService contestRegistrationService;

    @Resource
    private ContestRankingService contestRankingService;

    @Resource
    private UserService userService;

    @Override
    @Transactional
    public Long startVirtualParticipation(Long contestId, Long userId) {
        return startVirtualParticipation(contestId,userId,null);
    }
    @Override @Transactional
    public Long startVirtualParticipation(Long contestId, Long userId, Integer requestedDuration) {
        // 1. 参数校验
        ThrowUtils.throwIf(contestId == null || userId == null, ErrorCode.PARAMS_ERROR);

        // 2. 检查比赛是否存在
        Contest contest = contestService.getOne(new QueryWrapper<Contest>().eq("id", contestId).last("FOR UPDATE"));
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");

        // 3. 检查是否支持虚拟参赛
        ThrowUtils.throwIf(contest.getAllowVirtual() == null || contest.getAllowVirtual() != ContestConstant.VIRTUAL_ENABLED,
                ErrorCode.OPERATION_ERROR, "该比赛不支持虚拟参赛");

        // 4. 检查是否已经开始过虚拟参赛
        ContestVirtualParticipation existing = getByContestAndUser(contestId, userId);
        ThrowUtils.throwIf(existing != null, ErrorCode.OPERATION_ERROR, "已经开始过虚拟参赛");

        // 5. 检查是否已经正式参赛
        boolean isRegistered = contestRegistrationService.isRegistered(contestId, userId);
        ThrowUtils.throwIf(isRegistered, ErrorCode.OPERATION_ERROR, "已经正式参赛，无法虚拟参赛");

        // 6. 检查比赛是否已结束
        Date now = new Date();
        ThrowUtils.throwIf(now.before(contest.getEndTime()), ErrorCode.OPERATION_ERROR, "比赛尚未结束，无法开始虚拟参赛");

        // 7. 检查虚拟参赛时间限制
        if (contest.getVirtualStartTime() != null && now.before(contest.getVirtualStartTime())) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "虚拟参赛尚未开放");
        }
        if (contest.getVirtualEndTime() != null && now.after(contest.getVirtualEndTime())) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "虚拟参赛已结束");
        }

        // 8. 计算虚拟参赛时长
        long durationMillis = contest.getEndTime().getTime() - contest.getStartTime().getTime();
        int durationMinutes = (int) (durationMillis / 60000);

        if (requestedDuration != null) {
            ThrowUtils.throwIf(requestedDuration <= 0 || requestedDuration > durationMinutes, ErrorCode.PARAMS_ERROR, "虚拟参赛时长超出比赛时长");
            durationMinutes = requestedDuration; durationMillis = durationMinutes * 60000L;
        }
        // 8. 创建虚拟参赛记录
        ContestVirtualParticipation virtualParticipation = new ContestVirtualParticipation();
        virtualParticipation.setContestId(contestId);
        virtualParticipation.setUserId(userId);
        virtualParticipation.setStartTime(now);
        virtualParticipation.setDuration(durationMinutes);
        virtualParticipation.setEndTime(new Date(now.getTime() + durationMillis));
        virtualParticipation.setStatus(ContestConstant.VIRTUAL_STATUS_RUNNING);

        boolean saveResult = this.save(virtualParticipation);
        ThrowUtils.throwIf(!saveResult, ErrorCode.OPERATION_ERROR, "开始虚拟参赛失败");

        contestRankingService.updateAllRankings(contestId);

        log.info("用户 {} 开始虚拟参赛，比赛ID: {}", userId, contestId);
        return virtualParticipation.getId();
    }

    @Override
    @Transactional
    public boolean endVirtualParticipation(Long contestId, Long userId) {
        // 1. 参数校验
        ThrowUtils.throwIf(contestId == null || userId == null, ErrorCode.PARAMS_ERROR);

        // 2. 获取虚拟参赛记录
        ContestVirtualParticipation virtualParticipation = getByContestAndUser(contestId, userId);
        ThrowUtils.throwIf(virtualParticipation == null, ErrorCode.NOT_FOUND_ERROR, "虚拟参赛记录不存在");

        // 3. 检查虚拟参赛状态
        ThrowUtils.throwIf(virtualParticipation.getStatus() != ContestConstant.VIRTUAL_STATUS_RUNNING,
                ErrorCode.OPERATION_ERROR, "虚拟参赛未在进行中");

        // 4. 更新虚拟参赛状态
        virtualParticipation.setStatus(ContestConstant.VIRTUAL_STATUS_ENDED);
        if (virtualParticipation.getEndTime() == null || new Date().before(virtualParticipation.getEndTime()))
            virtualParticipation.setEndTime(new Date());

        boolean updateResult = this.updateById(virtualParticipation);
        ThrowUtils.throwIf(!updateResult, ErrorCode.OPERATION_ERROR, "结束虚拟参赛失败");

        contestRankingService.updateAllRankings(contestId);

        log.info("用户 {} 结束虚拟参赛，比赛ID: {}", userId, contestId);
        return true;
    }

    @Override
    public ContestVirtualParticipation getByContestAndUser(Long contestId, Long userId) {
        if (contestId == null || userId == null) {
            return null;
        }

        return this.getOne(new QueryWrapper<ContestVirtualParticipation>()
                .eq("contestId", contestId)
                .eq("userId", userId));
    }

    @Override
    public boolean isVirtualParticipating(Long contestId, Long userId) {
        return isVirtualParticipationValid(contestId, userId, new Date());
    }

    @Override
    public boolean isVirtualParticipationValid(Long contestId, Long userId, Date submitTime) {
        ContestVirtualParticipation virtualParticipation = getByContestAndUser(contestId, userId);
        if (virtualParticipation == null) {
            return false;
        }

        Date end = virtualParticipation.getEndTime();
        if (end == null && virtualParticipation.getDuration() != null)
            end = new Date(virtualParticipation.getStartTime().getTime() + virtualParticipation.getDuration() * 60000L);
        return Integer.valueOf(ContestConstant.VIRTUAL_STATUS_RUNNING).equals(virtualParticipation.getStatus())
                && submitTime != null && !submitTime.before(virtualParticipation.getStartTime())
                && end != null && submitTime.before(end);
    }

    @Override
    public List<VirtualParticipationVO> getVirtualParticipationList(Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR);

        List<ContestVirtualParticipation> participationList = this.list(new QueryWrapper<ContestVirtualParticipation>()
                .eq("contestId", contestId)
                .orderByDesc("createTime"));

        return convertToVOList(participationList);
    }

    @Override
    public List<VirtualParticipationVO> getUserVirtualParticipations(Long userId) {
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR);

        List<ContestVirtualParticipation> participationList = this.list(new QueryWrapper<ContestVirtualParticipation>()
                .eq("userId", userId)
                .orderByDesc("createTime"));

        return convertToVOList(participationList);
    }

    @Override
    public List<ContestVirtualParticipation> getRunningVirtualParticipations() {
        return this.list(new QueryWrapper<ContestVirtualParticipation>()
                .eq("status", ContestConstant.VIRTUAL_STATUS_RUNNING));
    }

    @Override
    public List<ContestVirtualParticipation> getTimeoutVirtualParticipations() {
        Date now = new Date();

        // 查询所有进行中的虚拟参赛，然后在代码中判断是否超时
        List<ContestVirtualParticipation> runningParticipations = this.list(new QueryWrapper<ContestVirtualParticipation>()
                .eq("status", ContestConstant.VIRTUAL_STATUS_RUNNING));

        return runningParticipations.stream()
                .filter(participation -> {
                    Contest contest = contestService.getById(participation.getContestId());
                    if (contest == null || participation.getStartTime() == null) {
                        return false;
                    }
                    // 计算结束时间（开始时间 + 比赛时长）
                    Date endTime = new Date(participation.getStartTime().getTime() +
                            participation.getDuration() * 60000L);
                    return now.after(endTime);
                })
                .collect(Collectors.toList());
    }

    @Override
    public boolean batchUpdateStatus(List<Long> ids, Integer status) {
        if (ids == null || ids.isEmpty() || status == null) {
            return false;
        }

        return this.baseMapper.batchUpdateStatus(ids, status) > 0;
    }

    @Override
    public int getVirtualParticipantCount(Long contestId) {
        if (contestId == null) {
            return 0;
        }

        return (int) this.count(new QueryWrapper<ContestVirtualParticipation>()
                .eq("contestId", contestId));
    }

    @Override
    public int getUserVirtualParticipationCount(Long userId) {
        if (userId == null) {
            return 0;
        }

        return (int) this.count(new QueryWrapper<ContestVirtualParticipation>()
                .eq("userId", userId));
    }

    @Override
    public boolean canStartVirtualParticipation(Long contestId, Long userId) {
        if (contestId == null || userId == null) {
            return false;
        }

        // 检查比赛是否存在
        Contest contest = contestService.getById(contestId);
        if (contest == null) {
            return false;
        }

        // 检查是否支持虚拟参赛
        if (contest.getAllowVirtual() == null || contest.getAllowVirtual() != ContestConstant.VIRTUAL_ENABLED) {
            return false;
        }

        Date now = new Date();

        // 检查比赛是否已结束
        if (now.before(contest.getEndTime())) {
            return false;
        }

        // 检查是否已经正式参赛
        if (contestRegistrationService.isRegistered(contestId, userId)) {
            return false;
        }

        // 检查是否已经开始过虚拟参赛
        if (getByContestAndUser(contestId, userId) != null) {
            return false;
        }

        // 检查虚拟参赛时间限制
        if (contest.getVirtualStartTime() != null && now.before(contest.getVirtualStartTime())) {
            return false;
        }
        return contest.getVirtualEndTime() == null || !now.after(contest.getVirtualEndTime());
    }

    @Override
    @Transactional
    public void autoEndTimeoutVirtualParticipations() {
        List<ContestVirtualParticipation> timeoutParticipations = getTimeoutVirtualParticipations();

        if (timeoutParticipations.isEmpty()) {
            return;
        }

        for (ContestVirtualParticipation participation : timeoutParticipations) {
            try {
                // 更新状态为已结束
                participation.setStatus(ContestConstant.VIRTUAL_STATUS_ENDED);
                this.updateById(participation);

                // 计算最终排名
                contestRankingService.updateAllRankings(participation.getContestId());

                log.info("自动结束超时虚拟参赛，用户ID: {}, 比赛ID: {}",
                        participation.getUserId(), participation.getContestId());
            } catch (Exception e) {
                log.error("自动结束虚拟参赛失败", e);
            }
        }
    }

    /**
     * 转换为VO列表
     */
    private List<VirtualParticipationVO> convertToVOList(List<ContestVirtualParticipation> participationList) {
        if (participationList.isEmpty()) {
            return java.util.Collections.emptyList();
        }

        // 获取用户信息
        List<Long> userIds = participationList.stream()
                .map(ContestVirtualParticipation::getUserId)
                .collect(Collectors.toList());
        Map<Long, User> userMap = userService.listByIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, user -> user));

        // 获取比赛信息
        List<Long> contestIds = participationList.stream()
                .map(ContestVirtualParticipation::getContestId)
                .collect(Collectors.toList());
        Map<Long, Contest> contestMap = contestService.listByIds(contestIds).stream()
                .collect(Collectors.toMap(Contest::getId, contest -> contest));

        return participationList.stream().map(participation -> {
            VirtualParticipationVO vo = new VirtualParticipationVO();
            BeanUtils.copyProperties(participation, vo);

            // 设置用户信息
            User user = userMap.get(participation.getUserId());
            if (user != null) {
                UserVO userVO = userService.getUserVO(user);
                vo.setUser(userVO);
            }

            // 设置比赛信息
            Contest contest = contestMap.get(participation.getContestId());
            if (contest != null) {
                vo.setContestTitle(contest.getTitle());
            }

            // 计算剩余时间
            if (participation.getStatus() == ContestConstant.VIRTUAL_STATUS_RUNNING) {
                // 从比赛获取时长信息
                if (contest != null && participation.getStartTime() != null) {
                    // 计算结束时间：开始时间 + 比赛时长
                    long endTime = participation.getStartTime().getTime() + participation.getDuration() * 60000L;
                    long remainingTime = endTime - System.currentTimeMillis();
                    vo.setRemainingTime(Math.max(0, remainingTime));
                }
            }

            return vo;
        }).collect(Collectors.toList());
    }
}
