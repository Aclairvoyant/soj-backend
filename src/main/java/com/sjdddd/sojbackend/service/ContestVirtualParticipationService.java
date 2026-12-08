package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.sjdddd.sojbackend.model.entity.ContestVirtualParticipation;
import com.sjdddd.sojbackend.model.vo.contest.VirtualParticipationVO;

import java.util.Date;
import java.util.List;

/**
 * 虚拟参赛服务
 */
public interface ContestVirtualParticipationService extends IService<ContestVirtualParticipation> {

    /**
     * 开始虚拟参赛
     */
    Long startVirtualParticipation(Long contestId, Long userId);
    Long startVirtualParticipation(Long contestId, Long userId, Integer duration);

    /**
     * 结束虚拟参赛
     */
    boolean endVirtualParticipation(Long contestId, Long userId);

    /**
     * 获取用户在指定比赛的虚拟参赛记录
     */
    ContestVirtualParticipation getByContestAndUser(Long contestId, Long userId);

    /**
     * 检查用户是否在虚拟参赛中
     */
    boolean isVirtualParticipating(Long contestId, Long userId);

    /**
     * 检查虚拟参赛是否有效
     */
    boolean isVirtualParticipationValid(Long contestId, Long userId, Date submitTime);

    /**
     * 获取虚拟参赛列表
     */
    List<VirtualParticipationVO> getVirtualParticipationList(Long contestId);

    /**
     * 获取用户的虚拟参赛列表
     */
    List<VirtualParticipationVO> getUserVirtualParticipations(Long userId);

    /**
     * 获取进行中的虚拟参赛
     */
    List<ContestVirtualParticipation> getRunningVirtualParticipations();

    /**
     * 获取超时的虚拟参赛
     */
    List<ContestVirtualParticipation> getTimeoutVirtualParticipations();

    /**
     * 批量更新虚拟参赛状态
     */
    boolean batchUpdateStatus(List<Long> ids, Integer status);

    /**
     * 获取比赛虚拟参赛人数
     */
    int getVirtualParticipantCount(Long contestId);

    /**
     * 获取用户虚拟参赛次数
     */
    int getUserVirtualParticipationCount(Long userId);

    /**
     * 检查是否可以开始虚拟参赛
     */
    boolean canStartVirtualParticipation(Long contestId, Long userId);

    /**
     * 自动结束超时的虚拟参赛
     */
    void autoEndTimeoutVirtualParticipations();
}