package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.sjdddd.sojbackend.model.entity.ContestRegistration;
import com.sjdddd.sojbackend.model.vo.contest.ContestRegistrationVO;

import java.util.List;

/**
 * 比赛报名服务
 */
public interface ContestRegistrationService extends IService<ContestRegistration> {

    /**
     * 报名比赛
     */
    boolean registerContest(Long contestId, Long userId);

    /**
     * 取消报名
     */
    boolean unregisterContest(Long contestId, Long userId);

    /**
     * 检查是否已报名
     */
    boolean isRegistered(Long contestId, Long userId);

    /**
     * 获取比赛报名人数
     */
    int getParticipantCount(Long contestId);

    /**
     * 获取用户报名的比赛数量
     */
    int getUserRegistrationCount(Long userId);

    /**
     * 获取比赛报名列表
     */
    List<ContestRegistrationVO> getRegistrationList(Long contestId);

    /**
     * 获取用户报名的比赛列表
     */
    List<ContestRegistration> getUserRegistrations(Long userId);

    /**
     * 检查是否可以报名
     */
    boolean canRegister(Long contestId, Long userId);

    /**
     * 批量报名
     */
    boolean batchRegister(Long contestId, List<Long> userIds);

    /**
     * 获取用户报名的比赛ID列表
     */
    List<Long> getUserRegisteredContestIds(Long userId);
    
    /**
     * 获取我的报名列表
     */
    List<ContestRegistrationVO> getMyRegistrations(Long userId);
}