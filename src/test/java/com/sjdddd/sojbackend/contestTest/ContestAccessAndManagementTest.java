package com.sjdddd.sojbackend.contestTest;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.mapper.ContestQuestionMapper;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.service.*;
import com.sjdddd.sojbackend.service.impl.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ContestAccessAndManagementTest {
    private Contest contest(){var c=new Contest();c.setId(1L);c.setCreatorId(7L);c.setType(1);c.setTitle("Contest");c.setIsPublic(0);c.setPassword("encrypted-original");c.setStartTime(new Date(1000000));c.setEndTime(new Date(1000000+7200000));return c;}
    private User user(){var u=new User();u.setId(8L);u.setUserRole("user");return u;}
    @Test void privateContentRequiresManagerApprovedRegistrationOrVirtualRecord(){
        var access=new ContestAccessService();var contests=mock(ContestService.class);var registrations=mock(ContestRegistrationService.class);var virtuals=mock(ContestVirtualParticipationService.class);
        ReflectionTestUtils.setField(access,"contestService",contests);ReflectionTestUtils.setField(access,"registrationService",registrations);ReflectionTestUtils.setField(access,"virtualService",virtuals);
        var c=contest();var u=user();assertFalse(access.canRead(c,null));assertFalse(access.canRead(c,u));
        when(registrations.isRegistered(1L,8L)).thenReturn(true);assertTrue(access.canRead(c,u));when(registrations.isRegistered(1L,8L)).thenReturn(false);
        when(virtuals.getByContestAndUser(1L,8L)).thenReturn(new ContestVirtualParticipation());assertTrue(access.canRead(c,u));
        c.setIsPublic(1);assertTrue(access.canRead(c,null));
    }
    @Test void deletedContestCannotBeRead(){var access=new ContestAccessService();ReflectionTestUtils.setField(access,"contestService",mock(ContestService.class));assertThrows(BusinessException.class,()->access.requireContest(1L));}
    @Test void questionVisibilityHonorsStartAndPrivateAccess(){
        var service=new ContestServiceImpl();var users=mock(UserService.class);var access=mock(ContestAccessService.class);
        ReflectionTestUtils.setField(service,"userService",users);ReflectionTestUtils.setField(service,"accessService",access);
        var c=contest();assertFalse(service.canViewContestQuestions(c,user()));when(access.canRead(c,user())).thenReturn(true);assertTrue(service.canViewContestQuestions(c,user()));
        c.setStartTime(new Date(System.currentTimeMillis()+100000));assertFalse(service.canViewContestQuestions(c,user()));
        var admin=user();admin.setUserRole("admin");assertTrue(service.canViewContestQuestions(c,admin));
    }
    @Test void metadataOnlyPatchRetainsPrivatePasswordAndValidatesMergedTimes(){
        var service=spy(new ContestServiceImpl());var existing=contest();doReturn(existing).when(service).getOne(any(Wrapper.class));doReturn(true).when(service).updateById(any());
        var patch=new Contest();patch.setId(1L);patch.setTitle("Renamed");patch.setPassword("");assertTrue(service.updateContest(patch,null,null));
        var captor=org.mockito.ArgumentCaptor.forClass(Contest.class);verify(service).updateById(captor.capture());assertEquals("encrypted-original",captor.getValue().getPassword());assertEquals(0,captor.getValue().getIsPublic());
        patch.setEndTime(new Date(500000));assertThrows(BusinessException.class,()->service.updateContest(patch,null,null));
    }
    @Test void editingSameQuestionRestoresUniqueRowRatherThanReinserting(){
        var service=spy(new ContestServiceImpl());var mapper=mock(ContestQuestionMapper.class);var questions=mock(ContestQuestionService.class);
        ReflectionTestUtils.setField(service,"questionMapper",mapper);ReflectionTestUtils.setField(service,"contestQuestionService",questions);
        doReturn(contest()).when(service).getOne(any(Wrapper.class));doReturn(true).when(service).updateById(any());
        var old=new ContestQuestion();old.setId(44L);old.setQuestionId(2L);old.setIsDelete(1);when(mapper.selectIncludingDeleted(1L)).thenReturn(List.of(old));when(mapper.restore(44L,1,200)).thenReturn(1);
        var patch=new Contest();patch.setId(1L);assertTrue(service.updateContest(patch,List.of(2L),List.of(200)));
        verify(mapper).restore(44L,1,200);verify(questions,never()).save(any());verify(questions,never()).removeByContestId(anyLong());
    }
    @Test void duplicateQuestionSelectionIsRejectedBeforePersistence(){
        var service=spy(new ContestServiceImpl());doReturn(contest()).when(service).getOne(any(Wrapper.class));doReturn(true).when(service).updateById(any());
        var patch=new Contest();patch.setId(1L);assertThrows(BusinessException.class,()->service.updateContest(patch,List.of(2L,2L),List.of(100,100)));
    }
    @Test void newlyCreatedAcmContestPersistsWaitingRevealState(){
        var service=spy(new ContestServiceImpl());var questions=mock(ContestQuestionService.class);
        ReflectionTestUtils.setField(service,"contestQuestionService",questions);when(questions.saveBatch(anyList())).thenReturn(true);
        doAnswer(i->{Contest c=i.getArgument(0);c.setId(99L);return true;}).when(service).save(any(Contest.class));
        var c=contest();c.setIsPublic(1);service.createContest(c,List.of(2L),List.of(100));
        assertEquals(1,c.getRevealStatus());assertEquals("[]",c.getRevealedUserIds());assertEquals(0,c.getRatingSettled());
    }
    @Test void metadataEditPreservesShortContestEndedManually(){
        var service=spy(new ContestServiceImpl());var existing=contest();existing.setStatus(2);existing.setEndTime(new Date(existing.getStartTime().getTime()+600000));
        doReturn(existing).when(service).getOne(any(Wrapper.class));doReturn(true).when(service).updateById(any());var patch=new Contest();patch.setId(1L);patch.setTitle("Metadata");
        assertTrue(service.updateContest(patch,null,null));patch.setEndTime(new Date(existing.getStartTime().getTime()-1000));assertThrows(BusinessException.class,()->service.updateContest(patch,null,null));
    }
    @Test void failedQuestionUpdateRollsBackInsteadOfReportingSuccess(){
        var service=spy(new ContestServiceImpl());var mapper=mock(ContestQuestionMapper.class);
        ReflectionTestUtils.setField(service,"questionMapper",mapper);doReturn(contest()).when(service).getOne(any(Wrapper.class));doReturn(true).when(service).updateById(any());
        var old=new ContestQuestion();old.setId(44L);old.setQuestionId(2L);when(mapper.selectIncludingDeleted(1L)).thenReturn(List.of(old));
        var patch=new Contest();patch.setId(1L);assertThrows(BusinessException.class,()->service.updateContest(patch,List.of(2L),List.of(100)));
    }
    @Test void publicProblemOnlyContainsExplicitSampleCases(){
        var service=spy(new ContestQuestionServiceImpl());var questions=mock(QuestionService.class);ReflectionTestUtils.setField(service,"questionService",questions);
        var cq=new ContestQuestion();cq.setQuestionId(2L);cq.setSortOrder(1);doReturn(List.of(cq)).when(service).getByContestId(1L);
        var q=new Question();q.setJudgeCase("[{\"input\":\"public\",\"output\":\"yes\",\"isSample\":true},{\"input\":\"secret\",\"output\":\"hidden\"}]");q.setAnswer("answer");when(questions.getById(2L)).thenReturn(q);
        var result=service.getContestQuestionVOList(1L,false).get(0);assertTrue(result.getJudgeCase().contains("public"));assertFalse(result.getJudgeCase().contains("secret"));assertNull(result.getAnswer());
    }
}
