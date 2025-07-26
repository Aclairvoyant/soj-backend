package com.sjdddd.sojbackend.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestRanking;
import com.sjdddd.sojbackend.model.vo.contest.ContestRankingVO;
import com.sjdddd.sojbackend.service.ContestRankingCacheService;
import com.sjdddd.sojbackend.service.ContestRankingService;
import com.sjdddd.sojbackend.service.ContestService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 比赛排名缓存服务实现
 */
@Service
@Slf4j
public class ContestRankingCacheServiceImpl implements ContestRankingCacheService {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private ContestRankingService contestRankingService;

    @Resource
    private ContestService contestService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String RANKING_CACHE_KEY = "contest:ranking:";
    private static final String VIRTUAL_RANKING_CACHE_KEY = "contest:virtual:ranking:";
    private static final String FROZEN_RANKING_CACHE_KEY = "contest:frozen:ranking:";
    private static final long CACHE_EXPIRE_TIME = 30; // 30分钟


    /**
     * 获取比赛类型
     */
    private Integer getContestType(Long contestId) {
        try {
            Contest contest = contestService.getById(contestId);
            return contest.getType();
        } catch (Exception e) {
            log.error("获取比赛类型失败，使用默认ACM类型: contestId={}", contestId, e);
            return ContestConstant.TYPE_ACM;
        }
    }

    @Override
    public List<ContestRankingVO> getRanking(Long contestId, int page, int size) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        String key = RANKING_CACHE_KEY + contestId;

        try {
            // 计算分页
            long start = (long) (page - 1) * size;
            long end = start + size - 1;

            // 从Redis ZSet获取排名数据
            Set<ZSetOperations.TypedTuple<Object>> rankingSet =
                redisTemplate.opsForZSet().reverseRangeWithScores(key, start, end);

            if (rankingSet == null || rankingSet.isEmpty()) {
                // 缓存不存在，从数据库获取并缓存
                return refreshAndGetRanking(contestId, page, size);
            }

            List<ContestRankingVO> rankings = new ArrayList<>();
            int rank = (page - 1) * size + 1;

            for (ZSetOperations.TypedTuple<Object> tuple : rankingSet) {
                String jsonData = (String) tuple.getValue();
                ContestRankingVO rankingVO = objectMapper.readValue(jsonData, ContestRankingVO.class);
                rankingVO.setRank(rank++);
                rankings.add(rankingVO);
            }

            return rankings;
        } catch (Exception e) {
            log.error("获取比赛排名缓存失败", e);
            // 缓存失败，直接从数据库获取
            return contestRankingService.getContestRanking(contestId, page, size);
        }
    }

    @Override
    public List<ContestRankingVO> getVirtualRanking(Long contestId, int page, int size) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        String key = VIRTUAL_RANKING_CACHE_KEY + contestId;

        try {
            // 计算分页
            long start = (long) (page - 1) * size;
            long end = start + size - 1;

            // 从Redis ZSet获取虚拟排名数据
            Set<ZSetOperations.TypedTuple<Object>> rankingSet =
                redisTemplate.opsForZSet().reverseRangeWithScores(key, start, end);

            if (rankingSet == null || rankingSet.isEmpty()) {
                // 缓存不存在，从数据库获取并缓存
                return refreshAndGetVirtualRanking(contestId, page, size);
            }

            List<ContestRankingVO> rankings = new ArrayList<>();
            int rank = (page - 1) * size + 1;

            for (ZSetOperations.TypedTuple<Object> tuple : rankingSet) {
                String jsonData = (String) tuple.getValue();
                ContestRankingVO rankingVO = objectMapper.readValue(jsonData, ContestRankingVO.class);
                rankingVO.setRank(rank++);
                rankings.add(rankingVO);
            }

            return rankings;
        } catch (Exception e) {
            log.error("获取虚拟参赛排名缓存失败", e);
            // 缓存失败，直接从数据库获取
            return contestRankingService.getVirtualRanking(contestId, page, size);
        }
    }

    @Override
    public void updateUserRanking(Long contestId, Long userId, ContestRanking ranking) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR, "用户ID不能为空");
        ThrowUtils.throwIf(ranking == null, ErrorCode.PARAMS_ERROR, "排名信息不能为空");

        String key = RANKING_CACHE_KEY + contestId;

        try {
            // 获取比赛信息来确定比赛类型
            Integer contestType = getContestType(contestId);

            // 计算排名分数
            double score = calculateRankingScore(ranking, contestType);

            // 转换为VO
            ContestRankingVO rankingVO = contestRankingService.getUserRanking(contestId, userId);
            if (rankingVO != null) {
                String jsonData = objectMapper.writeValueAsString(rankingVO);

                // 更新Redis ZSet
                redisTemplate.opsForZSet().add(key, jsonData, score);
                redisTemplate.expire(key, CACHE_EXPIRE_TIME, TimeUnit.MINUTES);
            }
        } catch (Exception e) {
            log.error("更新用户排名缓存失败", e);
        }
    }

    @Override
    public void updateVirtualRanking(Long contestId, Long userId, ContestRanking ranking) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR, "用户ID不能为空");
        ThrowUtils.throwIf(ranking == null, ErrorCode.PARAMS_ERROR, "排名信息不能为空");

        String key = VIRTUAL_RANKING_CACHE_KEY + contestId;

        try {
            // 获取比赛类型
            Integer contestType = getContestType(contestId);

            // 计算排名分数
            double score = calculateRankingScore(ranking, contestType);

            // 转换为VO
            ContestRankingVO rankingVO = contestRankingService.getUserRanking(contestId, userId);
            if (rankingVO != null) {
                String jsonData = objectMapper.writeValueAsString(rankingVO);

                // 更新Redis ZSet
                redisTemplate.opsForZSet().add(key, jsonData, score);
                redisTemplate.expire(key, CACHE_EXPIRE_TIME, TimeUnit.MINUTES);
            }
        } catch (Exception e) {
            log.error("更新虚拟参赛排名缓存失败", e);
        }
    }

    @Override
    public void deleteRankingCache(Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        String key = RANKING_CACHE_KEY + contestId;
        redisTemplate.delete(key);
    }

    @Override
    public void deleteVirtualRankingCache(Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        String key = VIRTUAL_RANKING_CACHE_KEY + contestId;
        redisTemplate.delete(key);
    }

    @Override
    public void refreshRankingCache(Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        // 删除旧缓存
        deleteRankingCache(contestId);

        // 预热缓存：获取前几页数据
        try {
            refreshAndGetRanking(contestId, 1, 100);
        } catch (Exception e) {
            log.error("刷新比赛排名缓存失败", e);
        }
    }

    @Override
    public void refreshVirtualRankingCache(Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        // 删除旧缓存
        deleteVirtualRankingCache(contestId);

        // 预热缓存：获取前几页数据
        try {
            refreshAndGetVirtualRanking(contestId, 1, 100);
        } catch (Exception e) {
            log.error("刷新虚拟参赛排名缓存失败", e);
        }
    }

    @Override
    public List<ContestRankingVO> getFrozenRanking(Long contestId, int page, int size) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        String key = FROZEN_RANKING_CACHE_KEY + contestId;

        try {
            String jsonData = (String) redisTemplate.opsForValue().get(key);
            if (jsonData != null) {
                List<ContestRankingVO> allRankings = objectMapper.readValue(jsonData,
                    new TypeReference<List<ContestRankingVO>>() {});

                // 分页处理
                int start = (page - 1) * size;
                int end = Math.min(start + size, allRankings.size());

                if (start < allRankings.size()) {
                    return allRankings.subList(start, end);
                }
            }

            // 缓存不存在，返回正常排名
            return getRanking(contestId, page, size);
        } catch (Exception e) {
            log.error("获取封榜排名缓存失败", e);
            return getRanking(contestId, page, size);
        }
    }

    @Override
    public void setFrozenRanking(Long contestId, List<ContestRankingVO> ranking) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");
        ThrowUtils.throwIf(ranking == null, ErrorCode.PARAMS_ERROR, "排名数据不能为空");

        String key = FROZEN_RANKING_CACHE_KEY + contestId;

        try {
            String jsonData = objectMapper.writeValueAsString(ranking);
            redisTemplate.opsForValue().set(key, jsonData, CACHE_EXPIRE_TIME * 2, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.error("设置封榜排名缓存失败", e);
        }
    }

    @Override
    public void deleteFrozenRankingCache(Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        String key = FROZEN_RANKING_CACHE_KEY + contestId;
        redisTemplate.delete(key);
    }

    @Override
    public double calculateRankingScore(ContestRanking ranking, Integer contestType) {
        if (ranking == null) {
            return 0.0;
        }

        // ACM赛制：按解题数排序，解题数相同按罚时排序
        if (Integer.valueOf(ContestConstant.TYPE_ACM).equals(contestType)) {
            // 分数 = 解题数 * 10000 - 罚时（秒）
            long solvedCount = ranking.getSolvedCount() != null ? ranking.getSolvedCount() : 0L;
            long totalTime = ranking.getTotalTime() != null ? ranking.getTotalTime() : 0L;
            return solvedCount * 10000.0 - totalTime;
        }

        // OI赛制：按总分排序，总分相同按用时排序
        // 分数 = 总分 * 10000 - 用时（秒）
        Integer totalScore = ranking.getTotalScore() != null ? ranking.getTotalScore() : 0;
        long totalTime = ranking.getTotalTime() != null ? ranking.getTotalTime() : 0L;
        return totalScore * 10000.0 - totalTime;
    }

    /**
     * 刷新并获取排名
     */
    private List<ContestRankingVO> refreshAndGetRanking(Long contestId, int page, int size) {
        List<ContestRankingVO> rankings = contestRankingService.getContestRanking(contestId, page, size);

        // 缓存到Redis
        String key = RANKING_CACHE_KEY + contestId;
        try {
            // 获取比赛类型
            Integer contestType = getContestType(contestId);

            for (ContestRankingVO ranking : rankings) {
                double score = calculateRankingScore(convertToEntity(ranking), contestType);
                String jsonData = objectMapper.writeValueAsString(ranking);
                redisTemplate.opsForZSet().add(key, jsonData, score);
            }
            redisTemplate.expire(key, CACHE_EXPIRE_TIME, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.error("缓存比赛排名失败", e);
        }

        return rankings;
    }

    /**
     * 刷新并获取虚拟排名
     */
    private List<ContestRankingVO> refreshAndGetVirtualRanking(Long contestId, int page, int size) {
        List<ContestRankingVO> rankings = contestRankingService.getVirtualRanking(contestId, page, size);

        // 缓存到Redis
        String key = VIRTUAL_RANKING_CACHE_KEY + contestId;
        try {
            // 获取比赛类型
            Integer contestType = getContestType(contestId);

            for (ContestRankingVO ranking : rankings) {
                double score = calculateRankingScore(convertToEntity(ranking), contestType);
                String jsonData = objectMapper.writeValueAsString(ranking);
                redisTemplate.opsForZSet().add(key, jsonData, score);
            }
            redisTemplate.expire(key, CACHE_EXPIRE_TIME, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.error("缓存虚拟参赛排名失败", e);
        }

        return rankings;
    }

    /**
     * 转换VO为Entity
     */
    private ContestRanking convertToEntity(ContestRankingVO vo) {
        ContestRanking entity = new ContestRanking();
        entity.setUserId(vo.getUserId());
        entity.setSolvedCount(vo.getAcceptCount()); // acceptCount corresponds to solvedCount
        entity.setTotalTime(vo.getTotalTime());
        entity.setTotalScore(vo.getTotalScore());
        return entity;
    }
}
