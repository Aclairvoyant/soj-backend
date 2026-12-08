package com.sjdddd.sojbackend.judge;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.judge.codesandbox.*;
import com.sjdddd.sojbackend.judge.codesandbox.model.*;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.service.*;
import com.sjdddd.sojbackend.service.impl.ContestJudgeServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.*;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class JudgeRetryStateMachineTest {
    private final Question question = new Question();
    private final CodeSandBox sandbox = mock(CodeSandBox.class);
    private final QuestionService questions = mock(QuestionService.class);

    @BeforeAll static void initLambdaMetadata() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "retry-test");
        TableInfoHelper.initTableInfo(assistant, QuestionSubmit.class);
        TableInfoHelper.initTableInfo(assistant, ContestSubmission.class);
        TableInfoHelper.initTableInfo(assistant, Contest.class);
    }

    @BeforeEach void setup() {
        question.setId(20L);
        question.setJudgeConfig("{\"timeLimit\":1000,\"memoryLimit\":262144,\"stackLimit\":65536}");
        question.setJudgeCase("[{\"input\":\"1 2\",\"output\":\"3\"}]");
        when(questions.getById(20L)).thenReturn(question);
    }

    private ExecuteCodeResponse accepted() {
        var info = new JudgeInfo(); info.setMessage("Accepted"); info.setTime(10L); info.setMemory(4096L);
        return ExecuteCodeResponse.builder().status(2).outputList(List.of("3")).judgeInfo(info).build();
    }

    private static void assertSet(LambdaUpdateWrapper<?> wrapper, String column, Object expected) {
        String assignment = Arrays.stream(wrapper.getSqlSet().split(","))
                .filter(s -> s.startsWith(column+"=")).findFirst().orElseThrow();
        assertTrue(wrapper.getParamNameValuePairs().entrySet().stream()
                .anyMatch(e -> assignment.contains("."+e.getKey()+"}") && Objects.equals(expected,e.getValue())), assignment);
    }

    @Test void normalSystemFailureResetsToWaitingAndSecondAttemptCommits() {
        var submissions = mock(QuestionSubmitService.class);
        var submit = new QuestionSubmit(); submit.setId(10L); submit.setQuestionId(20L);
        submit.setUserId(30L); submit.setLanguage("c"); submit.setCode("code"); submit.setStatus(0);
        when(submissions.getById(10L)).thenReturn(submit);
        var transitions = new ArrayList<LambdaUpdateWrapper<QuestionSubmit>>();
        when(submissions.update(any(Wrapper.class))).thenAnswer(inv -> { transitions.add(inv.getArgument(0)); return true; });
        when(submissions.update(any(QuestionSubmit.class),any(Wrapper.class))).thenReturn(true);
        var manager = mock(JudgeManager.class); when(manager.doJudge(any())).thenReturn(accepted().getJudgeInfo());
        var transaction = mock(TransactionTemplate.class);
        when(transaction.execute(any())).thenAnswer(inv -> ((TransactionCallback<?>)inv.getArgument(0)).doInTransaction(new SimpleTransactionStatus()));
        var service = new JudgeServiceImpl();
        ReflectionTestUtils.setField(service,"questionService",questions);
        ReflectionTestUtils.setField(service,"questionSubmitService",submissions);
        ReflectionTestUtils.setField(service,"judgeManager",manager);
        ReflectionTestUtils.setField(service,"transactionTemplate",transaction);
        ReflectionTestUtils.setField(service,"questionSolveService",mock(QuestionSolveService.class));
        ReflectionTestUtils.setField(service,"userCheckinService",mock(UserCheckinService.class));
        ReflectionTestUtils.setField(service,"type","remote");
        when(sandbox.executeCode(any())).thenThrow(new IllegalStateException("temporary failure")).thenReturn(accepted());
        try(var factory = mockStatic(CodeSandBoxFactory.class)) {
            factory.when(()->CodeSandBoxFactory.newInstance("remote")).thenReturn(sandbox);
            assertThrows(BusinessException.class,()->service.doJudge(10L));
            verify(submissions,never()).update(any(QuestionSubmit.class),any(Wrapper.class));
            service.doJudge(10L);
        }
        assertEquals(3,transitions.size());
        assertSet(transitions.get(0),"status",1); assertSet(transitions.get(1),"status",0); assertSet(transitions.get(2),"status",1);
        var finalUpdate = org.mockito.ArgumentCaptor.forClass(QuestionSubmit.class);
        verify(submissions).update(finalUpdate.capture(),any(Wrapper.class));
        assertEquals(2,finalUpdate.getValue().getStatus());
        assertTrue(finalUpdate.getValue().getJudgeInfo().contains("Accepted"));
        var request = org.mockito.ArgumentCaptor.forClass(ExecuteCodeRequest.class);
        verify(sandbox,times(2)).executeCode(request.capture());
        assertEquals(262144L,request.getValue().getMemoryLimit());
        assertEquals(1000L,request.getValue().getTimeLimit());
    }

    @Test void duplicateNormalClaimNeverCallsSandbox() {
        var submissions=mock(QuestionSubmitService.class);
        var submit=new QuestionSubmit(); submit.setQuestionId(20L);
        when(submissions.getById(10L)).thenReturn(submit);
        var transaction=mock(TransactionTemplate.class);when(transaction.execute(any())).thenReturn(false);
        var service=new JudgeServiceImpl();
        ReflectionTestUtils.setField(service,"questionService",questions);
        ReflectionTestUtils.setField(service,"questionSubmitService",submissions);
        ReflectionTestUtils.setField(service,"transactionTemplate",transaction);
        assertThrows(DuplicateJudgeException.class,()->service.doJudge(10L));
        verifyNoInteractions(sandbox);
    }

    @Test void contestSystemFailureResetsAndRankingRunsOnlyAfterSuccessfulCommit() {
        var submissions=mock(ContestSubmissionService.class);
        var submit=new ContestSubmission(); submit.setId(10L); submit.setContestId(40L);
        submit.setQuestionId(20L); submit.setUserId(30L); submit.setLanguage("c");submit.setCode("code");submit.setStatus(0);
        submit.setSubmitTime(new Date());
        when(submissions.getById(10L)).thenReturn(submit);
        var transitions=new ArrayList<LambdaUpdateWrapper<ContestSubmission>>();
        when(submissions.update(any(Wrapper.class))).thenAnswer(inv->{transitions.add(inv.getArgument(0));return true;});
        var contests=mock(ContestService.class); var contest=new Contest();contest.setId(40L);contest.setType(0);
        contest.setStartTime(new Date(System.currentTimeMillis()-60000));
        contest.setEndTime(new Date(System.currentTimeMillis()+60000));
        when(contests.getById(40L)).thenReturn(contest);
        var contestQuestions=mock(ContestQuestionService.class);
        var contestQuestion=new ContestQuestion();contestQuestion.setQuestionId(20L);contestQuestion.setScore(100);
        when(contestQuestions.getByContestId(40L)).thenReturn(List.of(contestQuestion));
        var ranking=mock(ContestRankingService.class);
        var service=new ContestJudgeServiceImpl();
        ReflectionTestUtils.setField(service,"contestSubmissionService",submissions);
        ReflectionTestUtils.setField(service,"contestService",contests);
        ReflectionTestUtils.setField(service,"questionService",questions);
        ReflectionTestUtils.setField(service,"contestRankingService",ranking);
        ReflectionTestUtils.setField(service,"contestQuestionService",contestQuestions);
        ReflectionTestUtils.setField(service,"objectMapper",new ObjectMapper());
        ReflectionTestUtils.setField(service,"sandboxType","remote");
        when(sandbox.executeCode(any())).thenReturn(ExecuteCodeResponse.systemError("temporary"),accepted());
        try(var factory=mockStatic(CodeSandBoxFactory.class)) {
            factory.when(()->CodeSandBoxFactory.newInstance("remote")).thenReturn(sandbox);
            assertThrows(BusinessException.class,()->service.executeContestJudge(10L));
            verifyNoInteractions(ranking);
            assertEquals("Accepted",service.executeContestJudge(10L).getMessage());
        }
        assertEquals(4,transitions.size());
        assertSet(transitions.get(0),"status",1); assertSet(transitions.get(1),"status",0);
        assertSet(transitions.get(2),"status",1); assertSet(transitions.get(3),"status",2);
        verify(ranking).updateUserRanking(eq(40L),eq(30L),eq(20L),anyInt());
    }

    @Test void duplicateContestClaimNeverUpdatesRanking() {
        var submissions=mock(ContestSubmissionService.class);
        var submit=new ContestSubmission();when(submissions.getById(10L)).thenReturn(submit);
        when(submissions.update(any(Wrapper.class))).thenReturn(false);
        var ranking=mock(ContestRankingService.class);
        var service=new ContestJudgeServiceImpl();
        ReflectionTestUtils.setField(service,"contestSubmissionService",submissions);
        ReflectionTestUtils.setField(service,"contestRankingService",ranking);
        assertThrows(DuplicateJudgeException.class,()->service.executeContestJudge(10L));
        verifyNoInteractions(ranking);
    }

    private void configureContestAdmission(com.sjdddd.sojbackend.service.impl.ContestSubmissionServiceImpl service) {
        var access=mock(ContestAccessService.class);
        var registration=mock(ContestRegistrationService.class);
        var contestQuestions=mock(ContestQuestionService.class);
        var contest=new Contest();contest.setId(40L);
        contest.setStartTime(new Date(System.currentTimeMillis()-60000));
        contest.setEndTime(new Date(System.currentTimeMillis()+60000));
        var cq=new ContestQuestion();cq.setQuestionId(20L);
        when(access.requireContest(40L)).thenReturn(contest);
        when(registration.isRegistered(40L,30L)).thenReturn(true);
        when(contestQuestions.getByContestId(40L)).thenReturn(List.of(cq));
        var transactionManager=mock(org.springframework.transaction.PlatformTransactionManager.class);
        when(transactionManager.getTransaction(any())).thenAnswer(i->new SimpleTransactionStatus());
        ReflectionTestUtils.setField(service,"accessService",access);
        ReflectionTestUtils.setField(service,"registrationService",registration);
        ReflectionTestUtils.setField(service,"questionService",contestQuestions);
        ReflectionTestUtils.setField(service,"virtualService",mock(ContestVirtualParticipationService.class));
        ReflectionTestUtils.setField(service,"transactionManager",transactionManager);
        TransactionSynchronizationManager.initSynchronization();
    }

    @Test void actualContestSubmitEntryCreatesPendingAuditBeforePublishing() {
        var service=spy(new com.sjdddd.sojbackend.service.impl.ContestSubmissionServiceImpl());
        configureContestAdmission(service);
        var lifecycle=mock(JudgeTaskLifecycle.class);
        var producer=mock(com.sjdddd.sojbackend.mq.CodeMqProducer.class);
        ReflectionTestUtils.setField(service,"taskLifecycle",lifecycle);
        ReflectionTestUtils.setField(service,"codeMqProducer",producer);
        doAnswer(inv->{((ContestSubmission)inv.getArgument(0)).setId(9007199254740993L);return true;}).when(service).save(any(ContestSubmission.class));
        try {
            assertEquals(9007199254740993L,service.submitToContest(40L,30L,20L,"c","code"));
            verifyNoInteractions(lifecycle,producer);
            TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCommit());
        } finally {TransactionSynchronizationManager.clearSynchronization();}
        var order=inOrder(lifecycle,producer);
        order.verify(lifecycle).enqueue(9007199254740993L,"c",true);
        order.verify(producer).sendMessage(com.sjdddd.sojbackend.constant.MqConstant.CONTEST_CODE_EXCHANGE_NAME,
            com.sjdddd.sojbackend.constant.MqConstant.CONTEST_CODE_ROUTING_KEY,"9007199254740993");
    }

    @Test void contestPublishFailureEndsSubmissionAndPendingAudit() {
        var service=spy(new com.sjdddd.sojbackend.service.impl.ContestSubmissionServiceImpl());
        configureContestAdmission(service);
        var lifecycle=mock(JudgeTaskLifecycle.class);
        var producer=mock(com.sjdddd.sojbackend.mq.CodeMqProducer.class);
        ReflectionTestUtils.setField(service,"taskLifecycle",lifecycle);ReflectionTestUtils.setField(service,"codeMqProducer",producer);
        doAnswer(inv->{((ContestSubmission)inv.getArgument(0)).setId(10L);return true;}).when(service).save(any(ContestSubmission.class));
        doReturn(true).when(service).update(any(Wrapper.class));
        doThrow(new IllegalStateException("MQ unavailable")).when(producer).sendMessage(anyString(),anyString(),anyString());
        try {
            assertEquals(10L,service.submitToContest(40L,30L,20L,"c","code"));
            TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCommit());
        } finally {TransactionSynchronizationManager.clearSynchronization();}
        verify(service).update(any(Wrapper.class));verify(lifecycle).failQueued(eq(10L),anyString());
    }

    @Test
    void judgeServiceHandlesMalformedJudgeConfigGracefully() {
        question.setJudgeConfig("not-valid-json");
        var submissions = mock(QuestionSubmitService.class);
        var submit = new QuestionSubmit();
        submit.setId(10L);
        submit.setQuestionId(20L);
        submit.setUserId(30L);
        submit.setLanguage("python");
        submit.setCode("print(input())");
        submit.setStatus(0);
        when(submissions.getById(10L)).thenReturn(submit);
        when(submissions.update(any(Wrapper.class))).thenReturn(true);
        when(submissions.update(any(QuestionSubmit.class), any(Wrapper.class))).thenReturn(true);

        var manager = mock(JudgeManager.class);
        when(manager.doJudge(any())).thenReturn(accepted().getJudgeInfo());
        var transaction = mock(TransactionTemplate.class);
        when(transaction.execute(any())).thenAnswer(inv ->
                ((TransactionCallback<?>) inv.getArgument(0)).doInTransaction(new SimpleTransactionStatus()));
        when(sandbox.executeCode(any())).thenReturn(accepted());

        var service = new JudgeServiceImpl();
        ReflectionTestUtils.setField(service, "questionService", questions);
        ReflectionTestUtils.setField(service, "questionSubmitService", submissions);
        ReflectionTestUtils.setField(service, "judgeManager", manager);
        ReflectionTestUtils.setField(service, "transactionTemplate", transaction);
        ReflectionTestUtils.setField(service, "questionSolveService", mock(QuestionSolveService.class));
        ReflectionTestUtils.setField(service, "userCheckinService", mock(UserCheckinService.class));
        ReflectionTestUtils.setField(service, "type", "remote");

        try (var factory = mockStatic(CodeSandBoxFactory.class)) {
            factory.when(() -> CodeSandBoxFactory.newInstance("remote")).thenReturn(sandbox);
            assertDoesNotThrow(() -> service.doJudge(10L));
        }

        var reqCaptor = org.mockito.ArgumentCaptor.forClass(ExecuteCodeRequest.class);
        verify(sandbox).executeCode(reqCaptor.capture());
        assertNull(reqCaptor.getValue().getTimeLimit());
        assertNull(reqCaptor.getValue().getMemoryLimit());
    }
}
