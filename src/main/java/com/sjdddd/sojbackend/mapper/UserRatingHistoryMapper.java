package com.sjdddd.sojbackend.mapper;

import com.sjdddd.sojbackend.model.entity.UserRatingHistory;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户积分历史Mapper
 */
@Mapper
public interface UserRatingHistoryMapper extends BaseMapper<UserRatingHistory> {
    @org.apache.ibatis.annotations.Select("SELECT * FROM user_rating_history WHERE contestId=#{contestId} AND userId=#{userId} ORDER BY isDelete,id LIMIT 1")
    UserRatingHistory selectIncludingDeleted(@org.apache.ibatis.annotations.Param("contestId") Long contestId, @org.apache.ibatis.annotations.Param("userId") Long userId);
    @org.apache.ibatis.annotations.Update("UPDATE user_rating_history SET isDelete=0, oldRating=#{oldRating}, newRating=#{newRating}, ratingChange=#{ratingChange}, reason=#{reason}, updateTime=NOW() WHERE id=#{id}")
    int restore(UserRatingHistory history);


}