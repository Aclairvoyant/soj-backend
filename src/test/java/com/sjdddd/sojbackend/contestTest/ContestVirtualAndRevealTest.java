package com.sjdddd.sojbackend.contestTest;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.model.vo.contest.ContestRankingVO;
import com.sjdddd.sojbackend.service.*;
import com.sjdddd.sojbackend.service.impl.ContestVirtualParticipationServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ContestVirtualAndRevealTest {
    Contest ended(){var c=new Contest();c.setId(1L);c.setType(1);c.setStatus(2);c.setAllowVirtual(1);c.setDuration(120);c.setRevealStatus(1);c.setStartTime(new Date(System.currentTimeMillis()-8000000));c.setEndTime(new Date(c.getStartTime().getTime()+7200000));return c;}
    @Test void virtualStartPersistsDurationAndEndPersistsFinalRanking(){
        var service=spy(new ContestVirtualParticipationServiceImpl());var contests=mock(ContestService.class);var registrations=mock(ContestRegistrationService.class);var rankings=mock(ContestRankingService.class);
        ReflectionTestUtils.setField(service,"contestService",contests);ReflectionTestUtils.setField(service,"contestRegistrationService",registrations);ReflectionTestUtils.setField(service,"contestRankingService",rankings);
        when(contests.getOne(any(Wrapper.class))).thenReturn(ended());var saved=new AtomicReference<ContestVirtualParticipation>();
        doAnswer(i->saved.get()).when(service).getByContestAndUser(1L,10L);
        doAnswer(i->{ContestVirtualParticipation v=i.getArgument(0);v.setId(99L);saved.set(v);return true;}).when(service).save(any());doReturn(true).when(service).updateById(any());
        assertEquals(99L,service.startVirtualParticipation(1L,10L,45));assertEquals(45,saved.get().getDuration());assertEquals(45*60000L,saved.get().getEndTime().getTime()-saved.get().getStartTime().getTime());
        assertTrue(service.isVirtualParticipationValid(1L,10L,new Date(saved.get().getStartTime().getTime()+1000)));
        service.endVirtualParticipation(1L,10L);assertEquals(2,saved.get().getStatus());assertFalse(service.isVirtualParticipating(1L,10L));verify(rankings,times(2)).updateAllRankings(1L);
    }
    @Test void virtualWindowRejectsBeforeStartAtEndAndEndedStatus(){
        var service=spy(new ContestVirtualParticipationServiceImpl());var v=new ContestVirtualParticipation();v.setStartTime(new Date(100000));v.setEndTime(new Date(200000));v.setStatus(1);doReturn(v).when(service).getByContestAndUser(1L,10L);
        assertFalse(service.isVirtualParticipationValid(1L,10L,new Date(99999)));assertTrue(service.isVirtualParticipationValid(1L,10L,new Date(100000)));assertFalse(service.isVirtualParticipationValid(1L,10L,new Date(200000)));v.setStatus(2);assertFalse(service.isVirtualParticipationValid(1L,10L,new Date(150000)));
    }
    @Test void rollingRevealAdvancesFromBottomWithoutRevealingSameUserTwice(){
        var reveal=new ContestRevealService();var contests=mock(ContestService.class);var rankings=mock(ContestRankingService.class);var submissions=mock(ContestSubmissionService.class);
        ReflectionTestUtils.setField(reveal,"contestService",contests);ReflectionTestUtils.setField(reveal,"rankingService",rankings);ReflectionTestUtils.setField(reveal,"submissionService",submissions);
        var c=ended();when(contests.getOne(any(Wrapper.class))).thenReturn(c);when(contests.canManageContest(c,10L)).thenReturn(true);when(contests.updateById(any())).thenReturn(true);
        var rows=List.of(10L,20L,30L).stream().map(id->{var row=new ContestRankingVO();row.setUserId(id);return row;}).toList();when(rankings.getOfficialRanking(1L,1,Integer.MAX_VALUE)).thenReturn(rows);
        reveal.advance(1L,10L,"start");assertEquals(2,c.getRevealStatus());reveal.advance(1L,10L,"next");assertEquals(Set.of(30L),reveal.revealed(c));
        reveal.advance(1L,10L,"next");assertEquals(Set.of(20L,30L),reveal.revealed(c));reveal.advance(1L,10L,"next");assertEquals(3,c.getRevealStatus());assertFalse(reveal.frozen(c));
        verify(contests,times(4)).updateById(c);
    }
    @Test void rollingRevealWaitsForJudgmentAndRequiresManager(){
        var reveal=new ContestRevealService();var contests=mock(ContestService.class);var submissions=mock(ContestSubmissionService.class);
        ReflectionTestUtils.setField(reveal,"contestService",contests);ReflectionTestUtils.setField(reveal,"submissionService",submissions);var c=ended();when(contests.getOne(any(Wrapper.class))).thenReturn(c);
        assertThrows(BusinessException.class,()->reveal.advance(1L,10L,"start"));when(contests.canManageContest(c,10L)).thenReturn(true);when(contests.updateById(any())).thenReturn(true);when(submissions.count(any(Wrapper.class))).thenReturn(1L);assertThrows(BusinessException.class,()->reveal.advance(1L,10L,"start"));verify(contests,never()).updateById(any());
    }
}
