package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.mapper.ContestRegistrationMapper;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestRegistration;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.vo.contest.ContestRegistrationVO;
import com.sjdddd.sojbackend.service.ContestRegistrationService;
import com.sjdddd.sojbackend.service.ContestService;
import com.sjdddd.sojbackend.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 比赛报名服务实现
 */
@Service
@Slf4j
public class ContestRegistrationServiceImpl extends ServiceImpl<ContestRegistrationMapper, ContestRegistration> 
        implements ContestRegistrationService {

    @Resource
    private ContestService contestService;

    @Resource
    private UserService userService;

    @Override
    @Transactional
    public boolean registerContest(Long contestId, Long userId) {
        ThrowUtils.throwIf(contestId == null || userId == null, ErrorCode.PARAMS_ERROR);

        // 检查比赛是否存在
        Contest contest = contestService.getOne(new QueryWrapper<Contest>().eq("id", contestId).last("FOR UPDATE"));
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");

        // 检查用户是否存在
        User user = userService.getById(userId);
        ThrowUtils.throwIf(user == null, ErrorCode.NOT_FOUND_ERROR, "用户不存在");

        // 检查是否已报名
        if (isRegistered(contestId, userId)) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "已经报名该比赛");
        }

        // 检查是否可以报名
        if (!canRegister(contestId, userId)) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "不满足报名条件");
        }

        // 创建报名记录
        ContestRegistration registration = new ContestRegistration();
        registration.setContestId(contestId);
        registration.setUserId(userId);
        registration.setStatus(ContestConstant.REGISTRATION_STATUS_APPROVED); // 直接通过
        registration.setCreateTime(new Date());
        registration.setUpdateTime(new Date());
        registration.setIsDelete(0);

        return this.save(registration);
    }

    @Override
    @Transactional
    public boolean unregisterContest(Long contestId, Long userId) {
        ThrowUtils.throwIf(contestId == null || userId == null, ErrorCode.PARAMS_ERROR);

        QueryWrapper<ContestRegistration> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("userId", userId)
                .eq("isDelete", 0);

        ContestRegistration registration = this.getOne(queryWrapper);
        if (registration == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "未找到报名记录");
        }

        // 检查比赛是否已开始
        Contest contest = contestService.getById(contestId);
        if (contest != null && new Date().after(contest.getStartTime())) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "比赛已开始，无法取消报名");
        }

        return this.removeById(registration.getId());
    }

    @Override
    public boolean isRegistered(Long contestId, Long userId) {
        if (contestId == null || userId == null) {
            return false;
        }

        QueryWrapper<ContestRegistration> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("userId", userId)
                .eq("status", ContestConstant.REGISTRATION_STATUS_APPROVED)
                .eq("isDelete", 0);

        return this.count(queryWrapper) > 0;
    }

    @Override
    public int getParticipantCount(Long contestId) {
        if (contestId == null) {
            return 0;
        }

        QueryWrapper<ContestRegistration> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("status", ContestConstant.REGISTRATION_STATUS_APPROVED)
                .eq("isDelete", 0);

        return (int) this.count(queryWrapper);
    }

    @Override
    public int getUserRegistrationCount(Long userId) {
        if (userId == null) {
            return 0;
        }

        QueryWrapper<ContestRegistration> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", userId)
                .eq("isDelete", 0);

        return (int) this.count(queryWrapper);
    }

    @Override
    public List<ContestRegistrationVO> getRegistrationList(Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR);

        QueryWrapper<ContestRegistration> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId)
                .eq("isDelete", 0)
                .orderByDesc("createTime");

        List<ContestRegistration> registrations = this.list(queryWrapper);

        return registrations.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    @Override
    public List<ContestRegistration> getUserRegistrations(Long userId) {
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR);

        QueryWrapper<ContestRegistration> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", userId)
                .eq("isDelete", 0)
                .orderByDesc("createTime");

        return this.list(queryWrapper);
    }

    @Override
    public List<Long> getUserRegisteredContestIds(Long userId) {
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR);

        QueryWrapper<ContestRegistration> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", userId)
                .eq("status", ContestConstant.REGISTRATION_STATUS_APPROVED)
                .eq("isDelete", 0)
                .select("contestId");

        List<ContestRegistration> registrations = this.list(queryWrapper);
        return registrations.stream()
                .map(ContestRegistration::getContestId)
                .collect(Collectors.toList());
    }

    @Override
    public boolean canRegister(Long contestId, Long userId) {
        if (contestId == null || userId == null) {
            return false;
        }

        Contest contest = contestService.getById(contestId);
        if (contest == null) {
            return false;
        }

        Date now = new Date();

        // 检查报名时间窗口
        if (contest.getRegisterStartTime() != null && now.before(contest.getRegisterStartTime())) {
            return false;
        }
        if (contest.getRegisterEndTime() != null && now.after(contest.getRegisterEndTime())) {
            return false;
        }

        // 检查比赛是否已开始（如果没有设置报名结束时间，则默认不能在比赛开始后报名）
        if (contest.getRegisterEndTime() == null && now.after(contest.getStartTime())) {
            return false;
        }

        // 检查是否已报名
        if (isRegistered(contestId, userId)) {
            return false;
        }

        // 检查人数限制
        if (contest.getMaxParticipants() != null) {
            int participantCount = getParticipantCount(contestId);
            if (participantCount >= contest.getMaxParticipants()) {
                return false;
            }
        }

        return true;
    }

    @Override
    public List<ContestRegistrationVO> getMyRegistrations(Long userId) {
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR);

        QueryWrapper<ContestRegistration> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userId", userId)
                .eq("isDelete", 0)
                .orderByDesc("createTime");

        List<ContestRegistration> registrations = this.list(queryWrapper);
        return registrations.stream().map(registration -> convertToVO(registration, userId)).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public boolean batchRegister(Long contestId, List<Long> userIds) {
        ThrowUtils.throwIf(contestId == null || userIds == null || userIds.isEmpty(), ErrorCode.PARAMS_ERROR);

        Contest contest = contestService.getOne(new QueryWrapper<Contest>().eq("id", contestId).last("FOR UPDATE"));
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");

        List<ContestRegistration> registrations = new ArrayList<>();
        Date now = new Date();

        for (Long userId : new java.util.LinkedHashSet<>(userIds)) {
            ThrowUtils.throwIf(userId == null || userId <= 0, ErrorCode.PARAMS_ERROR, "无效用户ID");
            if (!isRegistered(contestId, userId)) {
                ContestRegistration registration = new ContestRegistration();
                registration.setContestId(contestId);
                registration.setUserId(userId);
                registration.setStatus(ContestConstant.REGISTRATION_STATUS_APPROVED);
                registration.setCreateTime(now);
                registration.setUpdateTime(now);
                registration.setIsDelete(0);
                registrations.add(registration);
            }
        }

        if (registrations.isEmpty()) {
            return true;
        }

        ThrowUtils.throwIf(contest.getMaxParticipants() != null
            && getParticipantCount(contestId) + registrations.size() > contest.getMaxParticipants(),
            ErrorCode.OPERATION_ERROR, "比赛报名人数已满");

        return this.saveBatch(registrations);
    }

    /**
     * 转换为VO对象
     */
    private ContestRegistrationVO convertToVO(ContestRegistration registration) {
        return convertToVO(registration, null);
    }

    /**
     * 转换为VO对象（带用户状态信息）
     */
    private ContestRegistrationVO convertToVO(ContestRegistration registration, Long currentUserId) {
        if (registration == null) {
            return null;
        }

        ContestRegistrationVO vo = new ContestRegistrationVO();
        BeanUtils.copyProperties(registration, vo);
        
        // 设置报名时间为创建时间
        vo.setRegisterTime(registration.getCreateTime());

        // 获取用户信息
        if (registration.getUserId() != null) {
            User user = userService.getById(registration.getUserId());
            if (user != null) {
                vo.setUser(userService.getUserVO(user));
            }
        }

        // 获取比赛信息
        Contest contest = null;
        if (registration.getContestId() != null) {
            contest = contestService.getById(registration.getContestId());
            if (contest != null) {
                vo.setContestTitle(contest.getTitle());
            }
        }

        // 设置用户状态信息（如果提供了当前用户ID）
        if (currentUserId != null && contest != null) {
            // 对于已报名的比赛，isRegistered 总是 true
            vo.setIsRegistered(true);
            
            // 检查是否可以报名（对于已报名的比赛通常是false）
            vo.setCanRegister(canRegister(contest.getId(), currentUserId));
            
            // 检查是否可以开始虚拟参赛
            vo.setCanStartVirtual(canStartVirtualContest(contest, currentUserId));
        }

        return vo;
    }

    /**
     * 检查是否可以开始虚拟参赛
     */
    private boolean canStartVirtualContest(Contest contest, Long userId) {
        if (contest == null || userId == null) {
            return false;
        }

        // 检查是否允许虚拟参赛
        if (contest.getAllowVirtual() == null || contest.getAllowVirtual() != 1) {
            return false;
        }

        Date now = new Date();

        // 检查比赛是否已结束
        if (now.before(contest.getEndTime())) {
            return false;
        }

        // 检查是否已正式参赛
        if (isRegistered(contest.getId(), userId)) {
            return false;
        }

        // 检查虚拟参赛时间
        if (contest.getVirtualStartTime() != null && now.before(contest.getVirtualStartTime())) {
            return false;
        }
        if (contest.getVirtualEndTime() != null && now.after(contest.getVirtualEndTime())) {
            return false;
        }

        return true;
    }
}
