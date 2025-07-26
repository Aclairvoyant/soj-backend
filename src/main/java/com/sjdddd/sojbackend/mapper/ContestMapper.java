package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.Contest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

/**
 * 比赛 Mapper
 */
@Mapper
public interface ContestMapper extends BaseMapper<Contest> {
    
    /**
     * 根据状态获取比赛列表
     */
    List<Contest> selectByStatus(@Param("status") Integer status);
    
    /**
     * 根据时间范围获取比赛列表
     */
    List<Contest> selectByTimeRange(@Param("startTime") Date startTime, @Param("endTime") Date endTime);
    
    /**
     * 获取用户创建的比赛列表
     */
    List<Contest> selectByCreatorId(@Param("creatorId") Long creatorId);
    
    /**
     * 获取公开比赛列表
     */
    List<Contest> selectPublicContests();
    
    /**
     * 根据比赛类型获取比赛列表
     */
    List<Contest> selectByContestType(@Param("contestType") Integer contestType);
    
    /**
     * 获取进行中的比赛列表
     */
    List<Contest> selectRunningContests();
    
    /**
     * 获取即将开始的比赛列表
     */
    List<Contest> selectUpcomingContests(@Param("hours") Integer hours);
    
    /**
     * 更新比赛状态
     */
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);
    
    /**
     * 批量更新比赛状态
     */
    int batchUpdateStatus(@Param("ids") List<Long> ids, @Param("status") Integer status);
}