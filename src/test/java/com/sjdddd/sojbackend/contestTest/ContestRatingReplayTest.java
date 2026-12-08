package com.sjdddd.sojbackend.contestTest;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.sjdddd.sojbackend.mapper.*;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.service.*;
import com.sjdddd.sojbackend.service.impl.ContestRatingServiceImpl;
import org.junit.jupiter.api.*;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ContestRatingReplayTest {
    ContestRatingServiceImpl service;ContestRatingMapper mapper;UserRatingHistoryMapper historyMapper;
    ContestService contests;ContestRankingService rankings;ContestSubmissionService submissions;UserRatingService users;UserRatingHistoryService histories;
    List<Contest> timeline;Map<Long,ContestRating> stored;Map<Long,UserRatingHistory> historyRecords;UserRating user;
    Contest contest(long id){var c=new Contest();c.setId(id);c.setEndTime(new Date(id*100000));c.setStatus(2);c.setRatingSettled(1);c.setIsDelete(0);c.setTitle("Contest "+id);return c;}
    ContestRating rating(long id,int before,int after){var r=new ContestRating();r.setId(id);r.setContestId(id);r.setUserId(10L);r.setOldRating(before);r.setNewRating(after);r.setRatingChange(after-before);r.setIsDelete(0);return r;}
    @BeforeEach void setup(){
        service=new ContestRatingServiceImpl();mapper=mock(ContestRatingMapper.class);historyMapper=mock(UserRatingHistoryMapper.class);
        contests=mock(ContestService.class);rankings=mock(ContestRankingService.class);submissions=mock(ContestSubmissionService.class);users=mock(UserRatingService.class);histories=mock(UserRatingHistoryService.class);
        ReflectionTestUtils.setField(service,"baseMapper",mapper);ReflectionTestUtils.setField(service,"historyMapper",historyMapper);
        ReflectionTestUtils.setField(service,"contestService",contests);ReflectionTestUtils.setField(service,"contestRankingService",rankings);
        ReflectionTestUtils.setField(service,"submissionService",submissions);ReflectionTestUtils.setField(service,"userRatingService",users);ReflectionTestUtils.setField(service,"userRatingHistoryService",histories);
        timeline=new ArrayList<>(List.of(contest(1),contest(2)));stored=new LinkedHashMap<>();stored.put(1L,rating(1,1500,1516));stored.put(2L,rating(2,1516,1531));historyRecords=new HashMap<>();
        user=new UserRating();user.setId(100L);user.setUserId(10L);user.setCurrentRating(1531);user.setMaxRating(1531);user.setContestCount(2);
        when(mapper.selectTimelineContests()).thenReturn(timeline);when(mapper.selectIncludingDeleted()).thenAnswer(i->new ArrayList<>(stored.values()));
        when(mapper.restore(any())).thenAnswer(i->{ContestRating next=i.getArgument(0);BeanUtils.copyProperties(next,stored.get(next.getContestId()));return 1;});
        when(users.list()).thenReturn(List.of(user));when(users.getUserRating(10L)).thenReturn(user);when(users.updateById(any())).thenReturn(true);
        when(histories.list(any(Wrapper.class))).thenReturn(List.of());
        when(historyMapper.selectIncludingDeleted(anyLong(),eq(10L))).thenAnswer(i->historyRecords.get(i.<Long>getArgument(0)));
        when(histories.save(any())).thenAnswer(i->{UserRatingHistory h=i.getArgument(0);h.setId(h.getContestId());historyRecords.put(h.getContestId(),h);return true;});
        when(historyMapper.restore(any())).thenReturn(1);
        var rank=new ContestRanking();rank.setUserId(10L);rank.setRank(1);rank.setTotalScore(100);rank.setIsVirtual(0);
        when(rankings.list(any(Wrapper.class))).thenReturn(List.of(rank));when(contests.update(any(Wrapper.class))).thenReturn(true);
    }
    @Test void repeatedReplayDoesNotAddRatingsOrHistoryAgain(){
        assertTrue(service.recalculateRating(1L));assertEquals(1531,user.getCurrentRating());assertTrue(service.recalculateRating(1L));assertEquals(1531,user.getCurrentRating());
        assertEquals(1500,stored.get(1L).getOldRating());assertEquals(1516,stored.get(2L).getOldRating());assertEquals(2,user.getContestCount());assertEquals(2,historyRecords.size());
    }
    @Test void recalculatingLaterContestUsesPublishedEarlierResult(){
        assertTrue(service.recalculateRating(2L));assertEquals(1531,user.getCurrentRating());verify(rankings,never()).updateAllRankings(1L);verify(rankings).updateAllRankings(2L);
    }
    @Test void manualAdjustmentBetweenContestsIsAppliedOnce(){
        var adjustment=new UserRatingHistory();adjustment.setUserId(10L);adjustment.setOldRating(1516);adjustment.setNewRating(1566);adjustment.setRatingChange(50);adjustment.setCreateTime(new Date(150000));
        when(histories.list(any(Wrapper.class))).thenReturn(List.of(adjustment));
        service.recalculateRating(1L);assertEquals(1566,stored.get(2L).getOldRating());int value=user.getCurrentRating();service.recalculateRating(1L);assertEquals(value,user.getCurrentRating());
    }
    @Test void pendingJudgmentsBlockSettlement(){
        when(submissions.count(any(Wrapper.class))).thenReturn(1L);assertThrows(com.sjdddd.sojbackend.exception.BusinessException.class,()->service.recalculateRating(1L));verify(mapper,never()).restore(any());
    }
    @Test void laterReplayIncludesEarlierDirtyContest(){
        timeline.get(0).setRatingSettled(0);service.recalculateRating(2L);verify(rankings).updateAllRankings(1L);verify(rankings).updateAllRankings(2L);assertEquals(1531,user.getCurrentRating());
    }
    @Test void waitingRevealDoesNotPublishFinalRankThroughRatingHistory(){
        timeline.get(0).setType(1);timeline.get(0).setRevealStatus(1);
        assertThrows(com.sjdddd.sojbackend.exception.BusinessException.class,()->service.recalculateRating(1L));verify(histories,never()).save(any());verify(mapper,never()).restore(any());
    }
    @Test void failedFinalUserWriteCannotReportSuccessfulSettlement(){
        when(users.updateById(any())).thenReturn(false);assertThrows(com.sjdddd.sojbackend.exception.BusinessException.class,()->service.recalculateRating(1L));
    }
    @Test void deletedContestKeepsPublishedContributionInLaterReplay(){
        timeline.get(0).setIsDelete(1);service.recalculateRating(2L);assertEquals(1531,user.getCurrentRating());assertEquals(2,user.getContestCount());verify(rankings,never()).updateAllRankings(1L);
    }
    @Test void softDeletedRatingRowIsRestoredWithoutReinsertion(){stored.get(1L).setIsDelete(1);service.recalculateRating(1L);assertEquals(0,stored.get(1L).getIsDelete());verify(mapper,never()).insert(any(ContestRating.class));}
}
