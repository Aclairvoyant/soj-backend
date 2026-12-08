package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.ContestRanking;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 比赛排名 Mapper
 */
@Mapper
public interface ContestRankingMapper extends BaseMapper<ContestRanking> {
    @org.apache.ibatis.annotations.Select("SELECT * FROM contest_ranking WHERE contestId=#{contestId} AND userId=#{userId} AND isVirtual=#{isVirtual} LIMIT 1")
    ContestRanking selectIncludingDeleted(@Param("contestId") Long contestId,@Param("userId") Long userId,@Param("isVirtual") Integer isVirtual);
    @org.apache.ibatis.annotations.Update("UPDATE contest_ranking SET isDelete=0, `rank`=#{rank}, totalScore=#{totalScore}, totalTime=#{totalTime}, solvedCount=#{solvedCount}, problemScores=#{problemScores}, virtualParticipationId=#{virtualParticipationId}, lastSubmitTime=#{lastSubmitTime}, updateTime=NOW() WHERE id=#{id}")
    int restore(ContestRanking ranking);

    
    /**
     * 根据比赛ID获取排名列表
     */
    List<ContestRanking> selectByContestId(@Param("contestId") Long contestId);
    
    /**
     * 根据比赛ID获取正式参赛排名
     */
    List<ContestRanking> selectOfficialRankingByContestId(@Param("contestId") Long contestId);
    
    /**
     * 根据比赛ID获取虚拟参赛排名
     */
    List<ContestRanking> selectVirtualRankingByContestId(@Param("contestId") Long contestId);
    
    /**
     * 获取用户在比赛中的排名
     */
    ContestRanking selectByContestIdAndUserId(@Param("contestId") Long contestId, @Param("userId") Long userId);
    
    /**
     * 获取用户在比赛中的排名位置
     */
    Integer getUserRankPosition(@Param("contestId") Long contestId, @Param("userId") Long userId);
    
    /**
     * 批量更新排名
     */
    int batchUpdateRanking(@Param("list") List<ContestRanking> list);
    
    /**
     * 删除比赛排名
     */
    int deleteByContestId(@Param("contestId") Long contestId);
    
    /**
     * 获取比赛参赛人数
     */
    int countByContestId(@Param("contestId") Long contestId);
    
    /**
     * 获取比赛正式参赛人数
     */
    int countOfficialByContestId(@Param("contestId") Long contestId);
    
    /**
     * 获取比赛虚拟参赛人数
     */
    int countVirtualByContestId(@Param("contestId") Long contestId);
}