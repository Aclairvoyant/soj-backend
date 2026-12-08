package com.sjdddd.sojbackend.service.impl;

import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.model.entity.ContestRanking;
import com.sjdddd.sojbackend.model.vo.contest.ContestRankingVO;
import com.sjdddd.sojbackend.service.ContestRankingCacheService;
import com.sjdddd.sojbackend.service.ContestRankingService;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import java.util.List;

/** Compatibility facade. Visibility and ordering belong to the shared standings calculation. */
@Service
public class ContestRankingCacheServiceImpl implements ContestRankingCacheService {
    @Resource private ContestRankingService contestRankingService;
    @Resource private RedisTemplate<String,Object> redisTemplate;
    @Override public List<ContestRankingVO> getRanking(Long id,int page,int size){return contestRankingService.getContestRanking(id,page,size);}
    @Override public List<ContestRankingVO> getVirtualRanking(Long id,int page,int size){return contestRankingService.getVirtualRanking(id,page,size);}
    @Override public List<ContestRankingVO> getFrozenRanking(Long id,int page,int size){return contestRankingService.getFrozenRanking(id,page,size);}
    @Override public void updateUserRanking(Long id,Long user,ContestRanking ranking){deleteRankingCache(id);}
    @Override public void updateVirtualRanking(Long id,Long user,ContestRanking ranking){deleteVirtualRankingCache(id);}
    @Override public void refreshRankingCache(Long id){deleteRankingCache(id);}
    @Override public void refreshVirtualRankingCache(Long id){deleteVirtualRankingCache(id);}
    @Override public void deleteRankingCache(Long id){redisTemplate.delete(List.of("contest:rank:"+id,"contest:ranking:"+id));}
    @Override public void deleteVirtualRankingCache(Long id){redisTemplate.delete("contest:virtual:ranking:"+id);}
    @Override public void deleteFrozenRankingCache(Long id){redisTemplate.delete("contest:frozen:ranking:"+id);}
    @Override public void setFrozenRanking(Long id,List<ContestRankingVO> rankings){deleteFrozenRankingCache(id);}
    @Override public double calculateRankingScore(ContestRanking ranking,Integer type){
        if(ranking==null) return 0;
        if(ranking.getRank()!=null && ranking.getRank()>0) return -ranking.getRank();
        int primary=Integer.valueOf(1).equals(type)
            ? (ranking.getSolvedCount()==null?0:ranking.getSolvedCount())
            : (ranking.getTotalScore()==null?0:ranking.getTotalScore());
        return primary * 2147483648.0 - (ranking.getTotalTime()==null?0:Math.max(0,ranking.getTotalTime()));
    }
}
