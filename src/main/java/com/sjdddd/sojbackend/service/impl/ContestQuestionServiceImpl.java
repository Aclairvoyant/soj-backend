package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.mapper.ContestQuestionMapper;
import com.sjdddd.sojbackend.model.entity.ContestQuestion;
import com.sjdddd.sojbackend.model.entity.Question;
import com.sjdddd.sojbackend.model.vo.contest.ContestQuestionVO;
import com.sjdddd.sojbackend.service.ContestQuestionService;
import com.sjdddd.sojbackend.service.QuestionService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 比赛题目服务实现
 */
@Service
public class ContestQuestionServiceImpl extends ServiceImpl<ContestQuestionMapper, ContestQuestion>
        implements ContestQuestionService {

    @Resource
    private QuestionService questionService;

    @Override
    public List<ContestQuestion> getByContestId(Long contestId) {
        QueryWrapper<ContestQuestion> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId);
        queryWrapper.eq("isDelete", 0);
        queryWrapper.orderByAsc("sortOrder");
        return this.list(queryWrapper);
    }

    @Override
    public List<ContestQuestionVO> getContestQuestionVOList(Long contestId, Long userId) {
        List<ContestQuestion> contestQuestions = getByContestId(contestId);
        return contestQuestions.stream().map(contestQuestion -> {
            ContestQuestionVO contestQuestionVO = new ContestQuestionVO();
            BeanUtils.copyProperties(contestQuestion, contestQuestionVO);
            contestQuestionVO.setTitleAlias(String.valueOf((char)('A' + contestQuestion.getSortOrder() - 1)));

            // 获取题目详细信息
            Question question = questionService.getById(contestQuestion.getQuestionId());
            if (question != null) {
                contestQuestionVO.setTitle(question.getTitle());
                contestQuestionVO.setContent(question.getContent());
                contestQuestionVO.setJudgeConfig(question.getJudgeConfig());
                contestQuestionVO.setJudgeCase(publicSamples(question.getJudgeCase()));
                contestQuestionVO.setSubmitNum(question.getSubmitNum());
                contestQuestionVO.setAcceptedNum(question.getAcceptedNum());
            }

            return contestQuestionVO;
        }).collect(Collectors.toList());
    }

    @Override
    public boolean removeByContestId(Long contestId) {
        QueryWrapper<ContestQuestion> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId);
        return this.remove(queryWrapper);
    }

    @Override
    public boolean existsInContest(Long contestId, Long questionId) {
        QueryWrapper<ContestQuestion> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId);
        queryWrapper.eq("questionId", questionId);
        queryWrapper.eq("isDelete", 0);
        return this.count(queryWrapper) > 0;
    }

    @Override
    public int getQuestionCount(Long contestId) {
        QueryWrapper<ContestQuestion> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId);
        queryWrapper.eq("isDelete", 0);
        return (int) this.count(queryWrapper);
    }

    @Override
    public int getMaxOrder(Long contestId) {
        QueryWrapper<ContestQuestion> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId);
        queryWrapper.eq("isDelete", 0);
        queryWrapper.orderByDesc("sortOrder");
        queryWrapper.last("LIMIT 1");

        ContestQuestion contestQuestion = this.getOne(queryWrapper);
        return contestQuestion != null ? contestQuestion.getSortOrder() : 0;
    }

    @Override
    public ContestQuestion getByContestIdAndAlias(Long contestId, String alias) {
        QueryWrapper<ContestQuestion> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId);
        queryWrapper.eq("sortOrder", alias == null || alias.length()!=1 ? -1 : Character.toUpperCase(alias.charAt(0)) - 'A' + 1);
        queryWrapper.eq("isDelete", 0);
        return this.getOne(queryWrapper);
    }

    @Override
    public boolean saveBatch(List<ContestQuestion> contestQuestions) {
        return super.saveBatch(contestQuestions);
    }

    @Override
    public Map<Long, List<ContestQuestion>> getQuestionsByContestIds(List<Long> contestIds) {
        if (contestIds == null || contestIds.isEmpty()) {
            return java.util.Collections.emptyMap();
        }
        
        QueryWrapper<ContestQuestion> queryWrapper = new QueryWrapper<>();
        queryWrapper.in("contestId", contestIds);
        queryWrapper.eq("isDelete", 0);
        queryWrapper.orderByAsc("sortOrder");
        
        List<ContestQuestion> contestQuestions = this.list(queryWrapper);
        return contestQuestions.stream()
                .collect(Collectors.groupingBy(ContestQuestion::getContestId));
    }

    @Override
    public List<ContestQuestionVO> getContestQuestionVOList(List<ContestQuestion> contestQuestions) {
        if (contestQuestions == null || contestQuestions.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        
        return contestQuestions.stream().map(contestQuestion -> {
            ContestQuestionVO contestQuestionVO = new ContestQuestionVO();
            BeanUtils.copyProperties(contestQuestion, contestQuestionVO);
            contestQuestionVO.setTitleAlias(String.valueOf((char)('A' + contestQuestion.getSortOrder() - 1)));
            
            // 获取题目详细信息
            Question question = questionService.getById(contestQuestion.getQuestionId());
            if (question != null) {
                contestQuestionVO.setTitle(question.getTitle());
                contestQuestionVO.setContent(question.getContent());
                contestQuestionVO.setJudgeConfig(question.getJudgeConfig());
                contestQuestionVO.setJudgeCase(publicSamples(question.getJudgeCase()));
                contestQuestionVO.setSubmitNum(question.getSubmitNum());
                contestQuestionVO.setAcceptedNum(question.getAcceptedNum());
            }
            
            return contestQuestionVO;
        }).collect(Collectors.toList());
    }

    @Override
    public List<ContestQuestionVO> getContestQuestionVOList(Long contestId, boolean includeAnswer) {
        List<ContestQuestion> contestQuestions = getByContestId(contestId);
        if (contestQuestions == null || contestQuestions.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        
        return contestQuestions.stream().map(contestQuestion -> {
            ContestQuestionVO contestQuestionVO = new ContestQuestionVO();
            BeanUtils.copyProperties(contestQuestion, contestQuestionVO);
            contestQuestionVO.setTitleAlias(String.valueOf((char)('A' + contestQuestion.getSortOrder() - 1)));
            
            // 获取题目详细信息
            Question question = questionService.getById(contestQuestion.getQuestionId());
            if (question != null) {
                contestQuestionVO.setTitle(question.getTitle());
                contestQuestionVO.setContent(question.getContent());
                contestQuestionVO.setJudgeConfig(question.getJudgeConfig());
                contestQuestionVO.setJudgeCase(publicSamples(question.getJudgeCase()));
                contestQuestionVO.setSubmitNum(question.getSubmitNum());
                contestQuestionVO.setAcceptedNum(question.getAcceptedNum());
                contestQuestionVO.setTags(question.getTags());
                contestQuestionVO.setJudgeConfig(question.getJudgeConfig());
                
                // 根据参数决定是否包含答案和测试用例
                if (includeAnswer) {
                    contestQuestionVO.setAnswer(question.getAnswer());
                    contestQuestionVO.setJudgeCase(question.getJudgeCase());
                }
            }
            
            return contestQuestionVO;
        }).collect(Collectors.toList());
    }

    @Override
    public ContestQuestionVO getContestQuestionVO(Long contestId, Long questionId, boolean includeAnswer) {
        QueryWrapper<ContestQuestion> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("contestId", contestId);
        queryWrapper.eq("questionId", questionId);
        queryWrapper.eq("isDelete", 0);
        
        ContestQuestion contestQuestion = this.getOne(queryWrapper);
        if (contestQuestion == null) {
            return null;
        }
        
        ContestQuestionVO contestQuestionVO = new ContestQuestionVO();
        BeanUtils.copyProperties(contestQuestion, contestQuestionVO);
        contestQuestionVO.setTitleAlias(String.valueOf((char)('A' + contestQuestion.getSortOrder() - 1)));
        
        // 获取题目详细信息
        Question question = questionService.getById(contestQuestion.getQuestionId());
        if (question != null) {
            contestQuestionVO.setTitle(question.getTitle());
            contestQuestionVO.setContent(question.getContent());
                contestQuestionVO.setJudgeConfig(question.getJudgeConfig());
                contestQuestionVO.setJudgeCase(publicSamples(question.getJudgeCase()));
                contestQuestionVO.setSubmitNum(question.getSubmitNum());
                contestQuestionVO.setAcceptedNum(question.getAcceptedNum());
            contestQuestionVO.setTags(question.getTags());
            contestQuestionVO.setJudgeConfig(question.getJudgeConfig());
            
            // 根据参数决定是否包含答案和测试用例
            if (includeAnswer) {
                contestQuestionVO.setAnswer(question.getAnswer());
                contestQuestionVO.setJudgeCase(question.getJudgeCase());
            }
        }
        
        return contestQuestionVO;
    }

    @Override
    public int getContestQuestionCount(Long contestId) {
        return getQuestionCount(contestId);
    }
    private String publicSamples(String json) {
        if (json == null || json.isBlank()) return "[]";
        return cn.hutool.json.JSONUtil.toJsonStr(cn.hutool.json.JSONUtil.toList(json,
            com.sjdddd.sojbackend.model.dto.question.JudgeCase.class).stream()
            .filter(c -> Boolean.TRUE.equals(c.getIsSample())).toList());
    }
}
