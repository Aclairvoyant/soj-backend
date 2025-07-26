package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.ContestRegistration;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 比赛报名 Mapper
 */
@Mapper
public interface ContestRegistrationMapper extends BaseMapper<ContestRegistration> {
    
    /**
     * 根据比赛ID获取报名列表
     */
    List<ContestRegistration> selectByContestId(@Param("contestId") Long contestId);
    
    /**
     * 根据用户ID获取报名列表
     */
    List<ContestRegistration> selectByUserId(@Param("userId") Long userId);
    
    /**
     * 检查用户是否已报名
     */
    boolean existsRegistration(@Param("contestId") Long contestId, @Param("userId") Long userId);
    
    /**
     * 获取比赛报名人数
     */
    int countByContestId(@Param("contestId") Long contestId);
    
    /**
     * 获取用户报名的比赛数量
     */
    int countByUserId(@Param("userId") Long userId);
    
    /**
     * 批量插入报名记录
     */
    int batchInsert(@Param("list") List<ContestRegistration> list);
    
    /**
     * 删除报名记录
     */
    int deleteRegistration(@Param("contestId") Long contestId, @Param("userId") Long userId);
}