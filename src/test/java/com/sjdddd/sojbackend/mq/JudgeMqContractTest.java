package com.sjdddd.sojbackend.mq;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.rabbitmq.client.Channel;
import com.sjdddd.sojbackend.config.MessageQueueConfig;
import com.sjdddd.sojbackend.judge.*;
import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.mq.config.DynamicMqConfigManager;
import com.sjdddd.sojbackend.service.*;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static com.sjdddd.sojbackend.constant.MqConstant.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class JudgeMqContractTest {
    private final org.springframework.transaction.PlatformTransactionManager txManager =
            mock(org.springframework.transaction.PlatformTransactionManager.class);
    private CodeMqFailConsumer failConsumer() {
        var fail = new CodeMqFailConsumer();
        when(txManager.getTransaction(any())).thenAnswer(i ->
                new org.springframework.transaction.support.SimpleTransactionStatus());
        ReflectionTestUtils.setField(fail, "transactionTemplate", new org.springframework.transaction.support.TransactionTemplate(txManager));
        when(channel.isOpen()).thenReturn(true);
        return fail;
    }
    private final JudgeService judge = mock(JudgeService.class);
    private final ContestJudgeService contest = mock(ContestJudgeService.class);
    private final Channel channel = mock(Channel.class);
    private final DynamicMqConfigManager config = mock(DynamicMqConfigManager.class);
    private final DynamicCodeMqConsumer consumer = new DynamicCodeMqConsumer();

    @BeforeAll static void metadata() {
        var assistant=new MapperBuilderAssistant(new MybatisConfiguration(),"mq-test");
        TableInfoHelper.initTableInfo(assistant,QuestionSubmit.class);
        TableInfoHelper.initTableInfo(assistant,ContestSubmission.class);
    }
    @BeforeEach void setup() {
        when(config.isQueueRunning()).thenReturn(true);when(config.getMaxRetry()).thenReturn(1);when(config.getTaskTimeout()).thenReturn(5);
        ReflectionTestUtils.setField(consumer,"judgeService",judge);
        ReflectionTestUtils.setField(consumer,"contestJudgeService",contest);
        ReflectionTestUtils.setField(consumer,"configManager",config);
        consumer.init();
    }
    @AfterEach void cleanup() { consumer.destroy(); }

    @Test void ordinaryAndContestUseIndependentDeadLetterRoutes() {
        var config=new MessageQueueConfig();
        assertEquals(CODE_DLX_EXCHANGE,config.codeQueue().getArguments().get("x-dead-letter-exchange"));
        assertEquals(CONTEST_CODE_DLX_EXCHANGE,config.contestCodeQueue().getArguments().get("x-dead-letter-exchange"));
        assertEquals(CODE_DLX_ROUTING_KEY,config.codeDlxBinding().getRoutingKey());
        assertEquals(CONTEST_CODE_DLX_ROUTING_KEY,config.contestCodeDlxBinding().getRoutingKey());
        assertNotEquals(config.codeDlxBinding().getDestination(),config.contestCodeDlxBinding().getDestination());
    }
    @Test void normalAndContestRetrySystemFailuresThenAck() throws Exception {
        var result=new QuestionSubmit();result.setStatus(2);
        when(judge.doJudge(10L)).thenThrow(new IllegalStateException("transient")).thenReturn(result);
        when(contest.executeContestJudge(11L)).thenThrow(new IllegalStateException("transient")).thenReturn(new JudgeInfo());
        consumer.receiveMessage("10",channel,1L);consumer.receiveContestMessage("11",channel,2L);
        verify(judge,times(2)).doJudge(10L);verify(contest,times(2)).executeContestJudge(11L);
        verify(channel).basicAck(1L,false);verify(channel).basicAck(2L,false);
        assertEquals(0,consumer.getActiveTaskCount());
    }
    @Test void exhaustedSystemFailureEntersDlxWithoutRequeue() throws Exception {
        when(config.getMaxRetry()).thenReturn(0);
        when(judge.doJudge(10L)).thenThrow(new IllegalStateException("permanent"));
        consumer.receiveMessage("10",channel,3L);
        verify(channel).basicNack(3L,false,false);verify(channel,never()).basicAck(anyLong(),anyBoolean());
    }
    @Test void liveLeaseKeepsRedeliveryAvailableAfterACrash() throws Exception {
        var result = new QuestionSubmit();
        result.setStatus(2);
        when(config.getMaxRetry()).thenReturn(0);
        when(judge.doJudge(10L)).thenThrow(new JudgeLease.RetryDelivery()).thenReturn(result);
        when(contest.executeContestJudge(11L)).thenThrow(new JudgeLease.RetryDelivery()).thenReturn(new JudgeInfo());
        consumer.receiveMessage("10", channel, 11L);
        consumer.receiveContestMessage("11", channel, 12L);
        verify(judge, times(2)).doJudge(10L);
        verify(contest, times(2)).executeContestJudge(11L);
        verify(channel).basicAck(11L, false);
        verify(channel).basicAck(12L, false);
        verify(channel, never()).basicNack(anyLong(), anyBoolean(), anyBoolean());
    }
    @Test void duplicateDeliveryIsAcknowledgedAndMalformedPayloadIsNotRequeued() throws Exception {
        when(judge.doJudge(10L)).thenThrow(new DuplicateJudgeException());
        consumer.receiveMessage("10",channel,4L);consumer.receiveMessage("invalid",channel,5L);
        verify(judge).doJudge(10L);verify(channel).basicAck(4L,false);verify(channel).basicNack(5L,false,false);
    }
    @Test void deadLettersUpdateCorrectSubmissionTableAndRecordSystemError() throws Exception {
        var normal=mock(QuestionSubmitService.class);var contests=mock(ContestSubmissionService.class);
        var q=new QuestionSubmit();q.setStatus(0);var c=new ContestSubmission();c.setStatus(1);
        when(normal.getById(10L)).thenReturn(q);when(contests.getById(11L)).thenReturn(c);
        var updates=new ArrayList<LambdaUpdateWrapper<?>>();
        when(normal.update(any(Wrapper.class))).thenAnswer(inv->{updates.add(inv.getArgument(0));return true;});
        when(contests.update(any(Wrapper.class))).thenAnswer(inv->{updates.add(inv.getArgument(0));return true;});
        var fail=failConsumer();ReflectionTestUtils.setField(fail,"taskLifecycle",mock(JudgeTaskLifecycle.class));ReflectionTestUtils.setField(fail,"questionSubmitService",normal);ReflectionTestUtils.setField(fail,"contestSubmissionService",contests);
        fail.receiveMessage("10",channel,6L);fail.receiveContestMessage("11",channel,7L);
        assertEquals(2,updates.size());
        for(var update:updates) {
            assertTrue(update.getSqlSet().contains("status="));
            assertTrue(update.getParamNameValuePairs().values().stream().anyMatch(v->v instanceof String s && s.contains("System Error")));
        }
        verify(normal,never()).getById(11L);verify(contests,never()).getById(10L);
        verify(channel).basicAck(6L,false);verify(channel).basicAck(7L,false);
        fail.receiveMessage("bad",channel,8L);fail.receiveContestMessage("999",channel,9L);
        verify(channel).basicNack(8L,false,false);verify(channel).basicNack(9L,false,false);
    }
    @Test void delayedDeadLetterCannotOverwriteCompletedSubmission() throws Exception {
        var normal=mock(QuestionSubmitService.class);var q=new QuestionSubmit();q.setStatus(2);when(normal.getById(10L)).thenReturn(q);
        var fail=failConsumer();ReflectionTestUtils.setField(fail,"taskLifecycle",mock(JudgeTaskLifecycle.class));ReflectionTestUtils.setField(fail,"questionSubmitService",normal);
        fail.receiveMessage("10",channel,10L);
        verify(normal,never()).update(any(Wrapper.class));verify(channel).basicAck(10L,false);
    }

    @Test void failedAuditRollsBackAndRecoveryCommitsBeforeAck() throws Exception {
        var normal = mock(QuestionSubmitService.class);
        var submission = new QuestionSubmit(); submission.setStatus(0);
        when(normal.getById(42L)).thenReturn(submission);
        when(normal.update(any(Wrapper.class))).thenReturn(true);
        var lifecycle = mock(JudgeTaskLifecycle.class);
        doThrow(new IllegalStateException("db unavailable")).doNothing().when(lifecycle).failQueued(eq(42L), anyString());
        var fail = failConsumer();
        ReflectionTestUtils.setField(fail, "questionSubmitService", normal);
        ReflectionTestUtils.setField(fail, "taskLifecycle", lifecycle);
        fail.receiveMessage("42", channel, 42L);
        var order = inOrder(txManager, channel);
        order.verify(txManager).rollback(any());
        order.verify(txManager).commit(any());
        order.verify(channel).basicAck(42L, false);
        verify(normal, times(2)).update(any(Wrapper.class));
        verify(channel, never()).basicNack(anyLong(), anyBoolean(), anyBoolean());
    }

    @Test void redeliveryRepairsMissingAuditButDoesNotRewriteContestVerdict() throws Exception {
        var contests = mock(ContestSubmissionService.class);
        var submission = new ContestSubmission(); submission.setStatus(3);
        submission.setJudgeInfo("{\"message\":\"System Error\"}");
        when(contests.getById(42L)).thenReturn(submission);
        var lifecycle = mock(JudgeTaskLifecycle.class);
        var fail = failConsumer();
        ReflectionTestUtils.setField(fail, "contestSubmissionService", contests);
        ReflectionTestUtils.setField(fail, "taskLifecycle", lifecycle);
        fail.receiveContestMessage("42", channel, 42L);
        submission.setJudgeInfo("{\"message\":\"Wrong Answer\"}");
        fail.receiveContestMessage("42", channel, 43L);
        verify(contests, never()).update(any(Wrapper.class));
        verify(lifecycle, times(1)).failQueued(eq(42L), anyString());
        verify(channel).basicAck(42L, false); verify(channel).basicAck(43L, false);
    }
}
