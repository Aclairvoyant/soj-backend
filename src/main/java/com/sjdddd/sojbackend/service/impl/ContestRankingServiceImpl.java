package com.sjdddd.sojbackend.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.contest.ContestStandings;
import com.sjdddd.sojbackend.contest.ContestStandings.Row;
import com.sjdddd.sojbackend.contest.ContestStandings.Problem;
import com.sjdddd.sojbackend.mapper.ContestRankingMapper;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.model.vo.contest.*;
import com.sjdddd.sojbackend.service.*;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.stream.Collectors;

/** One calculation path for persisted, public, frozen and detailed standings. */
@Service
public class ContestRankingServiceImpl extends ServiceImpl<ContestRankingMapper, ContestRanking> implements ContestRankingService {
    @Resource @Lazy private ContestService contestService;
    @Resource private ContestQuestionService questionService;
    @Resource private QuestionService questionDetailsService;
    @Resource private ContestRegistrationService registrationService;
    @Resource @Lazy private ContestVirtualParticipationService virtualService;
    @Resource private ContestSubmissionService submissionService;
    @Resource private UserService userService;
    @Resource @Lazy private ContestRevealService revealService;

    private List<Row> snapshot(Long id, Integer category, boolean visible) {
        Contest c = contestService.getById(id);
        ThrowUtils.throwIf(c == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");
        var questions = questionService.getByContestId(id);
        var questionIds = questions.stream().map(ContestQuestion::getQuestionId).toList();
        Map<Long, Question> details = questionIds.isEmpty() ? Map.of() : questionDetailsService.listByIds(questionIds).stream()
            .collect(Collectors.toMap(Question::getId, q -> q));
        var official = registrationService.list(new QueryWrapper<ContestRegistration>().eq("contestId", id).eq("status", 1))
            .stream().map(ContestRegistration::getUserId).toList();
        var virtuals = virtualService.list(new QueryWrapper<ContestVirtualParticipation>().eq("contestId", id));
        var submissions = submissionService.list(new QueryWrapper<ContestSubmission>().eq("contestId", id));
        List<Row> result = ContestStandings.calculate(c, questions, details, official, virtuals, submissions,
            visible && revealService.frozen(c), visible ? revealService.revealed(c) : Set.of(), category);
        var userIds = result.stream().map(r -> r.getRanking().getUserId()).distinct().toList();
        Map<Long, User> users = userIds.isEmpty() ? Map.of() : userService.listByIds(userIds).stream().collect(Collectors.toMap(User::getId, u -> u));
        for (Row row : result) row.getRanking().setUser(userService.getUserVO(users.get(row.getRanking().getUserId())));
        return result;
    }
    private List<Row> page(Long id, Integer category, int page, int size) {
        ThrowUtils.throwIf(page < 1 || size < 1, ErrorCode.PARAMS_ERROR, "分页参数错误");
        return snapshot(id, category, true).stream().skip((long)(page - 1) * size).limit(size).toList();
    }
    private List<ContestRankingVO> generic(Long id, Integer category, int page, int size) {
        return page(id, category, page, size).stream().map(Row::getRanking).toList();
    }
    @Override public List<ContestRankingVO> getContestRanking(Long id, int p, int s) {return generic(id, null, p, s);}
    @Override public List<ContestRankingVO> getMixedRanking(Long id, int p, int s) {return generic(id, null, p, s);}
    @Override public List<ContestRankingVO> getOfficialRanking(Long id, int p, int s) {return generic(id, 0, p, s);}
    @Override public List<ContestRankingVO> getVirtualRanking(Long id, int p, int s) {return generic(id, 1, p, s);}
    @Override public List<ContestRankingVO> getFrozenRanking(Long id, int p, int s) {return generic(id, null, p, s);}
    @Override public boolean isFrozen(Long id) {var c=contestService.getById(id);return c != null && revealService.frozen(c);}
    @Override public ContestRankingVO getUserRanking(Long id, Long user) {
        return getUserRanking(id,user,null);
    }
    @Override public ContestRankingVO getUserRanking(Long id, Long user, Integer category) {
        return snapshot(id, category, true).stream().map(Row::getRanking).filter(r -> user.equals(r.getUserId()))
            .min(Comparator.comparing(ContestRankingVO::getParticipationType)).orElse(null);
    }
    @Override public Integer getUserRankPosition(Long id, Long user) {var r=getUserRanking(id,user);return r == null ? null : r.getRank();}
    @Override public int getParticipantCount(Long id) {return getOfficialParticipantCount(id) + getVirtualParticipantCount(id);}
    @Override public int getOfficialParticipantCount(Long id) {return registrationService.getParticipantCount(id);}
    @Override public int getVirtualParticipantCount(Long id) {return virtualService.getVirtualParticipantCount(id);}

    private ContestRanking entity(Long id, Row row) {
        ContestRanking r = new ContestRanking(); var vo=row.getRanking();
        r.setContestId(id); r.setUserId(vo.getUserId()); r.setIsVirtual(vo.getParticipationType());
        r.setVirtualParticipationId(row.getVirtualParticipationId()); r.setRank(vo.getRank());
        r.setTotalScore(vo.getTotalScore()); r.setTotalTime(vo.getTotalTime()); r.setSolvedCount(vo.getAcceptCount());
        r.setProblemScores(JSONUtil.toJsonStr(row.getProblems().stream().collect(Collectors.toMap(Problem::getQuestionId, Problem::getScore))));
        r.setLastSubmitTime(vo.getLastSubmitTime()); r.setUpdateTime(new Date()); r.setIsDelete(0);
        return r;
    }
    @Override public List<ContestRanking> calculateRanking(Long id) {
        List<ContestRanking> result = new ArrayList<>();
        // Separate category ranks are persisted; mixed ranks are calculated for each requested view.
        for (int category=0; category<=1; category++) for (Row row : snapshot(id, category, false)) result.add(entity(id, row));
        return result;
    }
    @Override public ContestRanking calculateUserRanking(Long id, Long user) {
        return snapshot(id, 0, false).stream().filter(r -> user.equals(r.getRanking().getUserId())).map(r -> entity(id,r)).findFirst().orElse(null);
    }
    @Override public ContestRanking calculateVirtualRanking(Long id, Long user) {
        return snapshot(id, 1, false).stream().filter(r -> user.equals(r.getRanking().getUserId())).map(r -> entity(id,r)).findFirst().orElse(null);
    }
    @Override @Transactional public boolean batchUpdateRanking(List<ContestRanking> rankings) {
        for (ContestRanking rank : rankings) {
            ContestRanking old = baseMapper.selectIncludingDeleted(rank.getContestId(),rank.getUserId(),rank.getIsVirtual());
            if (old == null) {
                rank.setCreateTime(new Date());
                ThrowUtils.throwIf(!save(rank), ErrorCode.OPERATION_ERROR, "保存比赛排名失败");
            } else {
                rank.setId(old.getId());
                ThrowUtils.throwIf(baseMapper.restore(rank) != 1, ErrorCode.OPERATION_ERROR, "更新比赛排名失败");
            }
        }
        return true;
    }
    @Override @Transactional public boolean updateAllRankings(Long id) {
        // Serialize concurrent judge completions for this contest before reading their committed results.
        contestService.getOne(new QueryWrapper<Contest>().eq("id", id).last("FOR UPDATE"));
        return batchUpdateRanking(calculateRanking(id));
    }
    @Override @Transactional public boolean updateUserRanking(Long id, Long user, Long question, Integer score) {return updateAllRankings(id);}
    @Override public boolean deleteContestRanking(Long id) {return remove(new QueryWrapper<ContestRanking>().eq("contestId", id));}

    private <T> T copy(Object source, java.util.function.Supplier<T> factory) {T target=factory.get();BeanUtils.copyProperties(source,target);return target;}
    private <T> List<T> records(Problem p, Date start, java.util.function.Supplier<T> factory) {
        return p.getSubmissions().stream().map(s -> {
            T record=copy(s,factory);var wrapper=new org.springframework.beans.BeanWrapperImpl(record);
            wrapper.setPropertyValue("submissionId",s.getId());
            wrapper.setPropertyValue("timeFromStart",ContestStandings.minutes(start,s.getSubmitTime()));
            if(wrapper.isWritableProperty("fullScore")) wrapper.setPropertyValue("fullScore",p.getFullScore());
            if(wrapper.isWritableProperty("scoreRate")) wrapper.setPropertyValue("scoreRate",(s.getScore()==null?0:s.getScore())/(double)p.getFullScore());
            if(wrapper.isWritableProperty("isAccepted")) wrapper.setPropertyValue("isAccepted",Integer.valueOf(2).equals(s.getStatus()));
            if(wrapper.isWritableProperty("isBestScore")) wrapper.setPropertyValue("isBestScore",Objects.equals(s.getSubmitTime(),p.getBestSubmitTime()));
            String message=s.getStatus()!=null && s.getStatus()<2 ? (s.getStatus()==0?"待判题":"判题中") : "";
            if(s.getJudgeInfo()!=null) {
                var json=JSONUtil.parseObj(s.getJudgeInfo());message=json.getStr("message",message);
                wrapper.setPropertyValue("timeUsed",json.getLong("time"));wrapper.setPropertyValue("memoryUsed",json.getLong("memory"));
                if(wrapper.isWritableProperty("judgeMessage"))wrapper.setPropertyValue("judgeMessage",message);
                if(record instanceof OISubmissionRecord oi)oi.setSubtaskScores(json.getStr("subtaskScores"));
            }
            wrapper.setPropertyValue("statusName",message);
            return record;
        }).toList();
    }
    private Date start(Long id, Row r) {return r.getRanking().getVirtualStartTime()!=null?r.getRanking().getVirtualStartTime():contestService.getById(id).getStartTime();}
    private List<ACMContestRankingVO> acm(Long id,Integer category,int p,int s) {
        return page(id,category,p,s).stream().map(r -> {
            var vo=copy(r.getRanking(),ACMContestRankingVO::new);vo.setTotalSubmitCount(r.getRanking().getSubmitCount());
            vo.setTotalPenaltyTime(r.getProblems().stream().mapToInt(Problem::getPenaltyTime).sum());
            vo.setProblemResults(r.getProblems().stream().map(problem -> {
                var result=copy(problem,ACMProblemResult::new);result.setSubmissionRecords(records(problem,start(id,r),ACMSubmissionRecord::new));return result;
            }).toList());return vo;
        }).toList();
    }
    private List<OIContestRankingVO> oi(Long id,Integer category,int p,int s) {
        return page(id,category,p,s).stream().map(r -> {
            var vo=copy(r.getRanking(),OIContestRankingVO::new);vo.setTotalSubmitCount(r.getRanking().getSubmitCount());
            vo.setFullScoreCount(r.getRanking().getAcceptCount());vo.setPartialScoreCount((int)r.getProblems().stream().filter(q->q.getScore()>0).count());
            vo.setTotalFullScore(r.getProblems().stream().mapToInt(Problem::getFullScore).sum());
            vo.setScoreRate(vo.getTotalFullScore()>0?vo.getTotalScore()/(double)vo.getTotalFullScore():0);
            vo.setProblemResults(r.getProblems().stream().map(problem -> {
                var result=copy(problem,OIProblemResult::new);var records=records(problem,start(id,r),OISubmissionRecord::new);
                result.setSubmissionRecords(records);result.setBestSubmission(records.stream().filter(x->Boolean.TRUE.equals(x.getIsBestScore())).findFirst().orElse(null));return result;
            }).toList());return vo;
        }).toList();
    }
    private List<IOIContestRankingVO> ioi(Long id,Integer category,int p,int s) {
        return page(id,category,p,s).stream().map(r -> {
            var vo=copy(r.getRanking(),IOIContestRankingVO::new);vo.setTotalSubmitCount(r.getRanking().getSubmitCount());
            vo.setFullScoreCount(r.getRanking().getAcceptCount());vo.setPartialScoreCount((int)r.getProblems().stream().filter(q->q.getScore()>0).count());
            vo.setTotalFullScore(r.getProblems().stream().mapToInt(Problem::getFullScore).sum());
            vo.setScoreRate(vo.getTotalFullScore()>0?vo.getTotalScore()/(double)vo.getTotalFullScore():0);
            vo.setSubtaskCompleteCount(r.getProblems().stream().mapToInt(Problem::getCompletedSubtaskCount).sum());
            vo.setTotalSubtaskCount(r.getProblems().stream().mapToInt(Problem::getTotalSubtaskCount).sum());
            vo.setProblemResults(r.getProblems().stream().map(problem -> {
                var result=copy(problem,IOIProblemResult::new);var records=records(problem,start(id,r),IOISubmissionRecord::new);
                result.setSubmissionRecords(records);result.setBestSubmission(records.stream().filter(x->Boolean.TRUE.equals(x.getIsBestScore())).findFirst().orElse(null));return result;
            }).toList());return vo;
        }).toList();
    }
    @Override public List<ACMContestRankingVO> getACMRanking(Long id,int p,int s){return acm(id,null,p,s);}
    @Override public List<ACMContestRankingVO> getACMOfficialRanking(Long id,int p,int s){return acm(id,0,p,s);}
    @Override public List<ACMContestRankingVO> getACMVirtualRanking(Long id,int p,int s){return acm(id,1,p,s);}
    @Override public List<OIContestRankingVO> getOIRanking(Long id,int p,int s){return oi(id,null,p,s);}
    @Override public List<OIContestRankingVO> getOIOfficialRanking(Long id,int p,int s){return oi(id,0,p,s);}
    @Override public List<OIContestRankingVO> getOIVirtualRanking(Long id,int p,int s){return oi(id,1,p,s);}
    @Override public List<IOIContestRankingVO> getIOIRanking(Long id,int p,int s){return ioi(id,null,p,s);}
    @Override public List<IOIContestRankingVO> getIOIOfficialRanking(Long id,int p,int s){return ioi(id,0,p,s);}
    @Override public List<IOIContestRankingVO> getIOIVirtualRanking(Long id,int p,int s){return ioi(id,1,p,s);}
}
