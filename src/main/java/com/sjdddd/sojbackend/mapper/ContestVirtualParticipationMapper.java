package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.ContestVirtualParticipation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 虚拟参赛 Mapper
 */
@Mapper
public interface ContestVirtualParticipationMapper extends BaseMapper<ContestVirtualParticipation> {
    
    /**
     * 根据比赛ID获取虚拟参赛列表
     */
    List<ContestVirtualParticipation> selectByContestId(@Param("contestId") Long contestId);
    
    /**
     * 根据用户ID获取虚拟参赛列表
     */
    List<ContestVirtualParticipation> selectByUserId(@Param("userId") Long userId);
    
    /**
     * 获取用户在指定比赛的虚拟参赛记录
     */
    ContestVirtualParticipation selectByContestIdAndUserId(@Param("contestId") Long contestId, @Param("userId") Long userId);
    
    /**
     * 检查用户是否在虚拟参赛中
     */
    boolean existsVirtualParticipation(@Param("contestId") Long contestId, @Param("userId") Long userId);
    
    /**
     * 获取进行中的虚拟参赛
     */
    List<ContestVirtualParticipation> selectRunningVirtualParticipations();
    
    /**
     * 获取超时的虚拟参赛
     */
    List<ContestVirtualParticipation> selectTimeoutVirtualParticipations();
    
    /**
     * 批量更新虚拟参赛状态
     */
    int batchUpdateStatus(@Param("ids") List<Long> ids, @Param("status") Integer status);
    
    /**
     * 获取比赛虚拟参赛人数
     */
    int countByContestId(@Param("contestId") Long contestId);
    
    /**
     * 获取用户虚拟参赛次数
     */
    int countByUserId(@Param("userId") Long userId);
}