package com.sjdddd.sojbackend.contestTest;

import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.judge.JudgeTaskLifecycle;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.mq.CodeMqProducer;
import com.sjdddd.sojbackend.service.*;
import com.sjdddd.sojbackend.service.impl.ContestSubmissionServiceImpl;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ContestAdmissionTest {
    ContestSubmissionServiceImpl service;
    ContestAccessService access;
    ContestRegistrationService registration;
    ContestVirtualParticipationService virtual;
    CodeMqProducer producer;
    JudgeTaskLifecycle lifecycle;
    AtomicReference<ContestSubmission> saved;
    Contest contest;
    @BeforeEach void setup(){
        service=spy(new ContestSubmissionServiceImpl());access=mock(ContestAccessService.class);
        registration=mock(ContestRegistrationService.class);virtual=mock(ContestVirtualParticipationService.class);
        var questions=mock(ContestQuestionService.class);producer=mock(CodeMqProducer.class);lifecycle=mock(JudgeTaskLifecycle.class);
        ReflectionTestUtils.setField(service,"accessService",access);ReflectionTestUtils.setField(service,"registrationService",registration);
        ReflectionTestUtils.setField(service,"questionService",questions);ReflectionTestUtils.setField(service,"virtualService",virtual);
        ReflectionTestUtils.setField(service,"codeMqProducer",producer);ReflectionTestUtils.setField(service,"taskLifecycle",lifecycle);
        contest=new Contest();contest.setId(1L);contest.setStartTime(new Date(System.currentTimeMillis()-60000));contest.setEndTime(new Date(System.currentTimeMillis()+60000));
        when(access.requireContest(1L)).thenReturn(contest);
        var question=new ContestQuestion();question.setQuestionId(2L);when(questions.getByContestId(1L)).thenReturn(List.of(question));
        saved=new AtomicReference<>();doAnswer(invocation->{ContestSubmission s=invocation.getArgument(0);s.setId(99L);saved.set(s);return true;}).when(service).save(any(ContestSubmission.class));
        var transactionManager=mock(org.springframework.transaction.PlatformTransactionManager.class);
        when(transactionManager.getTransaction(any())).thenAnswer(i->new org.springframework.transaction.support.SimpleTransactionStatus());
        ReflectionTestUtils.setField(service,"transactionManager",transactionManager);
        TransactionSynchronizationManager.initSynchronization();
    }
    @AfterEach void cleanup(){TransactionSynchronizationManager.clearSynchronization();}
    Long submit(){return service.submitToContest(1L,10L,2L,"cpp","int main(){}");}
    @Test void unregisteredUserCannotSubmit(){assertThrows(BusinessException.class,this::submit);assertNull(saved.get());verifyNoInteractions(producer);}
    @Test void foreignQuestionCannotReachQueue(){assertThrows(BusinessException.class,()->service.submitToContest(1L,10L,3L,"cpp","code"));assertNull(saved.get());}
    @Test void formalSubmissionMustBeWithinWindow(){when(registration.isRegistered(1L,10L)).thenReturn(true);contest.setEndTime(new Date(System.currentTimeMillis()-1000));assertThrows(BusinessException.class,this::submit);contest.setStartTime(new Date(System.currentTimeMillis()+100000));assertThrows(BusinessException.class,this::submit);}
    @Test void invalidLanguageAndBlankCodeCannotReachQueue(){assertThrows(BusinessException.class,()->service.submitToContest(1L,10L,2L,"ruby","code"));assertThrows(BusinessException.class,()->service.submitToContest(1L,10L,2L,"cpp"," "));}
    @Test void formalSubmissionIsQueuedOnlyAfterCommit(){
        when(registration.isRegistered(1L,10L)).thenReturn(true);assertEquals(99L,submit());assertEquals(0,saved.get().getIsVirtual());
        verifyNoInteractions(producer,lifecycle);TransactionSynchronizationManager.getSynchronizations().forEach(s->s.afterCommit());
        verify(lifecycle).enqueue(99L,"cpp",true);verify(producer).sendMessage(anyString(),anyString(),eq("99"));
    }
    @Test void validVirtualSessionCanSubmitAfterOfficialEnd(){
        contest.setEndTime(new Date(System.currentTimeMillis()-10000));var participation=new ContestVirtualParticipation();participation.setId(77L);
        when(virtual.getByContestAndUser(1L,10L)).thenReturn(participation);when(virtual.isVirtualParticipationValid(eq(1L),eq(10L),any())).thenReturn(true);
        submit();assertEquals(1,saved.get().getIsVirtual());assertEquals(77L,saved.get().getVirtualParticipationId());verifyNoInteractions(registration);
    }
    @Test void expiredVirtualSessionCannotBeUsedAsFormalSubmission(){
        contest.setEndTime(new Date(System.currentTimeMillis()-10000));when(virtual.getByContestAndUser(1L,10L)).thenReturn(new ContestVirtualParticipation());assertThrows(BusinessException.class,this::submit);
    }
}
