package com.sjdddd.sojbackend.service.impl;

import com.sjdddd.sojbackend.mapper.ProblemSetQuestionMapper;
import com.sjdddd.sojbackend.service.ProblemSetStatService;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

/**
 * 题单统计服务实现
 * @author sjdddd
 */
@Service
public class ProblemSetStatServiceImpl implements ProblemSetStatService {
    
    @Resource
    private ProblemSetQuestionMapper problemSetQuestionMapper;
    
    @Override
    public ProblemSetProgressStat getUserProgressStat(Long userId, Long problemSetId) {
        return problemSetQuestionMapper.practiceProgress(problemSetId, userId);
    }
}
