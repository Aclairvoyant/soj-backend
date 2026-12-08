package com.sjdddd.sojbackend.distributed;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeTaskRecord;
import com.sjdddd.sojbackend.distributed.service.impl.TaskQueueServiceImpl;
import com.sjdddd.sojbackend.mq.DynamicCodeMqConsumer;
import com.sjdddd.sojbackend.service.QuestionSubmitService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class QueueCancelTransactionTest {
    @Test void interruptedOnlyAfterSuccessfulCommit() {
        var service = spy(new TaskQueueServiceImpl());
        var consumer = mock(DynamicCodeMqConsumer.class);
        var submissions = mock(QuestionSubmitService.class);
        var task = new DistributedJudgeTaskRecord(); task.setId(8L); task.setTaskId(12L); task.setStatus(1);
        doReturn(task).when(service).getById(8L);
        doReturn(true).when(service).update(any(Wrapper.class));
        when(submissions.update(any(Wrapper.class))).thenReturn(true);
        ReflectionTestUtils.setField(service, "dynamicCodeMqConsumer", consumer);
        ReflectionTestUtils.setField(service, "questionSubmitService", submissions);
        for (boolean commit : new boolean[]{false, true}) {
            TransactionSynchronizationManager.initSynchronization();
            try {
                assertTrue(service.cancelTask(8L));
                verifyNoInteractions(consumer);
                if (commit) TransactionSynchronizationUtils.triggerAfterCommit();
                TransactionSynchronizationUtils.triggerAfterCompletion(commit ? TransactionSynchronization.STATUS_COMMITTED
                        : TransactionSynchronization.STATUS_ROLLED_BACK);
            } finally {
                TransactionSynchronizationManager.clearSynchronization();
            }
            if (commit) verify(consumer).cancelTask("normal:12");
            else verifyNoInteractions(consumer);
        }
    }
}
