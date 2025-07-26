package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.ContestRating;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 比赛积分 Mapper
 */
@Mapper
public interface ContestRatingMapper extends BaseMapper<ContestRating> {
    
    /**
     * 根据比赛ID获取积分列表
     */
    List<ContestRating> selectByContestId(@Param("contestId") Long contestId);
    
    /**
     * 根据用户ID获取积分列表
     */
    List<ContestRating> selectByUserId(@Param("userId") Long userId);
    
    /**
     * 获取用户在指定比赛的积分记录
     */
    ContestRating selectByContestIdAndUserId(@Param("contestId") Long contestId, @Param("userId") Long userId);
    
    /**
     * 批量插入积分记录
     */
    int batchInsert(@Param("list") List<ContestRating> list);
    
    /**
     * 获取比赛积分统计
     */
    int countByContestId(@Param("contestId") Long contestId);
    
    /**
     * 获取用户参赛次数
     */
    int countByUserId(@Param("userId") Long userId);
}