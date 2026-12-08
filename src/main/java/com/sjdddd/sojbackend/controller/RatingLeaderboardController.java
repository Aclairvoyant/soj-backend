package com.sjdddd.sojbackend.controller;

import com.sjdddd.sojbackend.common.*;
import com.sjdddd.sojbackend.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

@RestController
@RequestMapping("/rating/leaderboard")
@RequiredArgsConstructor
public class RatingLeaderboardController {
    private final NamedParameterJdbcTemplate jdbc;

    @GetMapping("/page")
    public BaseResponse<Map<String,Object>> page(@RequestParam(defaultValue="all") String period,
            @RequestParam(defaultValue="") String keyword, @RequestParam(defaultValue="1") int page,
            @RequestParam(defaultValue="20") int size) {
        if (!List.of("all","month","week").contains(period) || page < 1 || size < 1 || size > 100)
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        Map<String,Object> args = new HashMap<>();
        args.put("keyword", keyword.trim());
        args.put("limit", size);
        args.put("offset", ((long)page-1)*size);
        String from = " FROM user_rating r JOIN `user` u ON r.userId=u.id AND u.isDelete=0 ";
        String score = "r.currentRating";
        String delta = "COALESCE((SELECT h.ratingChange FROM user_rating_history h WHERE h.userId=r.userId AND h.isDelete=0 ORDER BY h.createTime DESC,h.id DESC LIMIT 1),0)";
        if (!period.equals("all")) {
            LocalDate today = LocalDate.now();
            args.put("start", (period.equals("month") ? today.withDayOfMonth(1) :
                    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))).atStartOfDay());
            args.put("end", today.plusDays(1).atStartOfDay());
            from += " JOIN (SELECT userId,SUM(ratingChange) AS gain FROM user_rating_history WHERE isDelete=0 AND createTime>=:start AND createTime<:end GROUP BY userId) h ON h.userId=r.userId ";
            score = "h.gain";
            delta = "h.gain";
        }
        from += " WHERE r.isDelete=0 ";
        String whereName = "LOCATE(:keyword,COALESCE(userName,''))>0 OR CAST(userId AS CHAR)=:keyword OR :keyword=''";
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM (SELECT r.userId,u.userName"+from+") entries WHERE "+whereName,args,Long.class);
        String ranked = "SELECT r.userId,u.userName,r.currentRating AS points,"+delta+" AS delta,ROW_NUMBER() OVER (ORDER BY "+score+" DESC,r.userId) AS positionInBoard"+from;
        var rows = jdbc.query("SELECT * FROM ("+ranked+") entries WHERE "+whereName+" ORDER BY positionInBoard LIMIT :limit OFFSET :offset",args,
                (rs,n) -> Map.of("userId",rs.getString("userId"),"userName",Objects.toString(rs.getString("userName"),""),
                                 "points",rs.getInt("points"),"change",rs.getInt("delta"),"position",rs.getLong("positionInBoard")));
        return ResultUtils.success(Map.of("records",rows,"total",total));
    }
}
