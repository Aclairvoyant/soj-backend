package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.ContestQuestion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 比赛题目 Mapper
 */
@Mapper
public interface ContestQuestionMapper extends BaseMapper<ContestQuestion> {
    
    /**
     * 根据比赛ID获取题目列表
     */
    List<ContestQuestion> selectByContestId(@Param("contestId") Long contestId);
    
    /**
     * 根据题目ID获取关联的比赛列表
     */
    List<ContestQuestion> selectByQuestionId(@Param("questionId") Long questionId);
    
    /**
     * 批量插入比赛题目
     */
    int batchInsert(@Param("list") List<ContestQuestion> list);
    
    /**
     * 删除比赛所有题目
     */
    int deleteByContestId(@Param("contestId") Long contestId);
    
    /**
     * 获取比赛题目数量
     */
    int countByContestId(@Param("contestId") Long contestId);
    
    /**
     * 检查题目是否存在于比赛中
     */
    boolean existsInContest(@Param("contestId") Long contestId, @Param("questionId") Long questionId);
    
    /**
     * 获取比赛中题目的最大顺序号
     */
    Integer getMaxOrderByContestId(@Param("contestId") Long contestId);
}