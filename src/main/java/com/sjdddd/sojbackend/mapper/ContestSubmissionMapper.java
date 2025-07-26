package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.ContestSubmission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 比赛提交 Mapper
 */
@Mapper
public interface ContestSubmissionMapper extends BaseMapper<ContestSubmission> {
    
    /**
     * 根据比赛ID获取提交列表
     */
    List<ContestSubmission> selectByContestId(@Param("contestId") Long contestId);
    
    /**
     * 根据用户ID获取提交列表
     */
    List<ContestSubmission> selectByUserId(@Param("userId") Long userId);
    
    /**
     * 获取用户在指定比赛的提交记录
     */
    List<ContestSubmission> selectByContestIdAndUserId(@Param("contestId") Long contestId, @Param("userId") Long userId);
    
    /**
     * 获取用户最佳提交
     */
    ContestSubmission selectBestSubmission(@Param("contestId") Long contestId, @Param("userId") Long userId, @Param("questionId") Long questionId);
    
    /**
     * 批量插入提交记录
     */
    int batchInsert(@Param("list") List<ContestSubmission> list);
    
    /**
     * 获取比赛提交统计
     */
    int countByContestId(@Param("contestId") Long contestId);
    
    /**
     * 获取用户提交统计
     */
    int countByUserId(@Param("contestId") Long contestId, @Param("userId") Long userId);
}