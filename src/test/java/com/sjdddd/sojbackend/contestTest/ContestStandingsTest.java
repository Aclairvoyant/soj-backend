package com.sjdddd.sojbackend.contestTest;

import com.sjdddd.sojbackend.contest.ContestStandings;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.service.ContestRevealService;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ContestStandingsTest {
    private final long base=1_000_000_000L;
    private Date time(int minute){return new Date(base+minute*60000L);}
    private Contest contest(int type){var c=new Contest();c.setId(1L);c.setType(type);c.setStartTime(time(0));c.setEndTime(time(120));c.setPenaltyTime(7);return c;}
    private ContestQuestion question(long id,int full){var q=new ContestQuestion();q.setQuestionId(id);q.setContestId(1L);q.setSortOrder((int)id);q.setScore(full);return q;}
    private ContestSubmission submit(long user,long question,int minute,int status,int score){var s=new ContestSubmission();s.setId((long)minute);s.setContestId(1L);s.setUserId(user);s.setQuestionId(question);s.setSubmitTime(time(minute));s.setStatus(status);s.setScore(score);s.setIsVirtual(0);return s;}
    private List<ContestStandings.Row> calculate(Contest c,List<ContestSubmission> submissions,boolean frozen,Set<Long> revealed){return ContestStandings.calculate(c,List.of(question(1,200)),Map.of(),List.of(10L,20L,30L),List.of(),submissions,frozen,revealed,0);}
    @Test void frozenSnapshotKeepsZeroSubmittersAndPostFreezeSubmitters(){
        var c=contest(1);int freeze=ContestStandings.minutes(c.getStartTime(),ContestStandings.freezeTime(c));
        var rows=calculate(c,List.of(submit(10,1,10,2,100),submit(20,1,freeze+1,2,100)),true,Set.of());
        assertEquals(3,rows.size());assertEquals(100,rows.get(0).getRanking().getTotalScore());
        assertEquals(0,rows.stream().filter(r->r.getRanking().getUserId()==20).findFirst().orElseThrow().getRanking().getTotalScore());
        assertEquals(0,rows.stream().filter(r->r.getRanking().getUserId()==30).findFirst().orElseThrow().getRanking().getSubmitCount());
    }
    @Test void onlyRevealedUserGetsPostFreezeResults(){
        var rows=calculate(contest(1),List.of(submit(10,1,115,2,100),submit(20,1,116,2,100)),true,Set.of(10L));
        assertEquals(100,rows.stream().filter(r->r.getRanking().getUserId()==10).findFirst().orElseThrow().getRanking().getTotalScore());
        assertEquals(0,rows.stream().filter(r->r.getRanking().getUserId()==20).findFirst().orElseThrow().getRanking().getTotalScore());
    }
    @Test void pendingDoesNotAddPenaltyAndConfiguredPenaltyIsUsed(){
        var rows=calculate(contest(1),List.of(submit(10,1,2,0,0),submit(10,1,3,1,0),submit(10,1,4,3,0),submit(10,1,10,2,100)),false,Set.of());
        var winner=rows.get(0);assertEquals(17,winner.getRanking().getTotalTime());assertEquals(1,winner.getProblems().get(0).getWrongSubmitCount());
        assertEquals(7,winner.getProblems().get(0).getPenaltyTime());
    }
    @Test void ignoresForeignQuestionsAndOutOfWindowSubmissions(){
        var rows=calculate(contest(1),List.of(submit(10,99,3,2,100),submit(10,1,-1,2,100),submit(10,1,120,2,100)),false,Set.of());
        assertTrue(rows.stream().allMatch(r->r.getRanking().getTotalScore()==0 && r.getRanking().getSubmitCount()==0));
    }
    @Test void zeroSubmittersSortDeterministicallyWithTiedRanks(){
        var a=calculate(contest(2),List.of(),false,Set.of());var b=calculate(contest(3),List.of(),false,Set.of());
        assertEquals(List.of(10L,20L,30L),a.stream().map(r->r.getRanking().getUserId()).toList());
        assertTrue(b.stream().allMatch(r->r.getRanking().getRank()==1));
    }
    @Test void virtualUsesOwnStartAndParticipationId(){
        var v=new ContestVirtualParticipation();v.setId(99L);v.setUserId(10L);v.setContestId(1L);v.setStartTime(time(2880));v.setEndTime(time(3000));v.setDuration(120);
        var s=submit(10,1,2890,2,100);s.setIsVirtual(1);s.setVirtualParticipationId(99L);
        var wrongSession=submit(10,1,2881,2,100);wrongSession.setIsVirtual(1);wrongSession.setVirtualParticipationId(98L);
        var rows=ContestStandings.calculate(contest(1),List.of(question(1,200)),Map.of(),List.of(),List.of(v),List.of(s,wrongSession),false,Set.of(),1);
        assertEquals(10,rows.get(0).getRanking().getTotalTime());assertEquals(1,rows.get(0).getRanking().getSubmitCount());assertEquals(1,rows.get(0).getRanking().getParticipationType());
    }
    @Test void oiRetainsCustomFullScoreAndPartialScore(){
        var rows=calculate(contest(2),List.of(submit(10,1,10,3,120)),false,Set.of());
        assertEquals(120,rows.get(0).getRanking().getTotalScore());assertEquals(200,rows.get(0).getProblems().get(0).getFullScore());assertEquals(0.6,rows.get(0).getProblems().get(0).getScoreRate());
    }
    @Test void ioiDoesNotInventSubtasks(){var rows=calculate(contest(3),List.of(),false,Set.of());assertEquals(0,rows.get(0).getProblems().get(0).getTotalSubtaskCount());}
    @Test void subtaskMetadataComesFromQuestionConfiguration(){
        var detail=new Question();detail.setId(1L);detail.setJudgeConfig("{\"enableSubtasks\":true,\"totalScore\":100,\"subtasks\":[{\"subtaskNumber\":1,\"subtaskName\":\"small\",\"score\":40},{\"subtaskNumber\":2,\"score\":60}]}");
        var submission=submit(10,1,10,3,80);submission.setJudgeInfo("{\"subtaskScores\":\"[{\\\"subtaskNumber\\\":1,\\\"fullScore\\\":40,\\\"score\\\":40},{\\\"subtaskNumber\\\":2,\\\"fullScore\\\":60,\\\"score\\\":0}]\"}");
        var rows=ContestStandings.calculate(contest(3),List.of(question(1,200)),Map.of(1L,detail),List.of(10L),List.of(),List.of(submission),false,Set.of(),0);
        var problem=rows.get(0).getProblems().get(0);assertEquals(2,problem.getTotalSubtaskCount());assertEquals(1,problem.getCompletedSubtaskCount());assertEquals(80,problem.getSubtaskResults().get("1").getScore());
    }
    @Test void shortContestCannotFreezeBeforeStartOrAtStart(){
        var c=contest(1);c.setEndTime(time(30));assertTrue(ContestStandings.freezeTime(c).after(c.getStartTime()));
        long now=System.currentTimeMillis();c.setStartTime(new Date(now+600000));c.setEndTime(new Date(now+2400000));
        assertFalse(new ContestRevealService().frozen(c));
        c.setType(2);c.setStartTime(new Date(now-1000));assertFalse(new ContestRevealService().frozen(c));
    }
    @Test void oldEndedContestsRemainPublicAndPendingRevealStaysFrozen(){
        var c=contest(1);var service=new ContestRevealService();assertFalse(service.frozen(c));c.setRevealStatus(1);assertTrue(service.frozen(c));c.setRevealStatus(3);assertFalse(service.frozen(c));
    }
}
