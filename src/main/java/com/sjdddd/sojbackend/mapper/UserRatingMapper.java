package com.sjdddd.sojbackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sjdddd.sojbackend.model.entity.UserRating;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户积分表 Mapper
 */
public interface UserRatingMapper extends BaseMapper<UserRating> {

    /**
     * 根据用户ID获取积分信息
     */
    UserRating selectByUserId(@Param("userId") Long userId);

    /**
     * 获取积分排行榜
     */
    List<UserRating> selectRatingLeaderboard(@Param("offset") int offset, @Param("limit") int limit);

    /**
     * 获取用户积分排名
     */
    Integer selectUserRatingRank(@Param("userId") Long userId, @Param("currentRating") Integer currentRating);

    /**
     * 获取积分统计信息
     */
    List<java.util.Map<String, Object>> selectRatingStats();

    /**
     * 批量更新积分
     */
    int batchUpdateRating(@Param("userRatings") List<UserRating> userRatings);
}