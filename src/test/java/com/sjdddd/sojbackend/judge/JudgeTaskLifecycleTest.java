package com.sjdddd.sojbackend.judge;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeTaskRecord;
import com.sjdddd.sojbackend.mapper.DistributedJudgeTaskRecordMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class JudgeTaskLifecycleTest {
    private final DistributedJudgeTaskRecordMapper mapper=mock(DistributedJudgeTaskRecordMapper.class);
    private JudgeTaskLifecycle lifecycle() {
        var lifecycle=new JudgeTaskLifecycle();ReflectionTestUtils.setField(lifecycle,"enabled",true);ReflectionTestUtils.setField(lifecycle,"mapper",mapper);return lifecycle;
    }
    @Test void pendingAuditPreservesSnowflakeStringAndContestPriority() {
        lifecycle().enqueue(9007199254740993L,"c",true);
        var record=org.mockito.ArgumentCaptor.forClass(DistributedJudgeTaskRecord.class);verify(mapper).insert(record.capture());
        assertEquals(0,record.getValue().getStatus());assertEquals("HIGH",record.getValue().getPriority());assertNotNull(record.getValue().getCreateTime());
        assertTrue(record.getValue().getTaskDetails().contains("\"taskId\":\"9007199254740993\""));
        assertTrue(record.getValue().getTaskDetails().contains("\"isContest\":true"));
    }
    @Test void deadLetterEndsOnlyPendingAndRunningAuditRows() {
        lifecycle().failQueued(10L,"exhausted");
        var wrapper=org.mockito.ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper.class);
        verify(mapper).update(isNull(),wrapper.capture());
        String sql=wrapper.getValue().getSqlSegment();assertTrue(sql.contains("taskId ="));assertTrue(sql.contains("status IN"));
        assertTrue(wrapper.getValue().getSqlSet().contains("endTime="));assertTrue(wrapper.getValue().getParamNameValuePairs().containsValue("exhausted"));
    }
    @Test void auditStorageFailureDoesNotBlockPublishingPath() {
        when(mapper.insert(any(DistributedJudgeTaskRecord.class))).thenThrow(new IllegalStateException("audit unavailable"));
        assertDoesNotThrow(()->lifecycle().enqueue(10L,"c",false));
    }
    @Test void failureAuditPersistenceErrorPropagatesToDeliveryTransaction() {
        when(mapper.update(isNull(), any(Wrapper.class))).thenThrow(new IllegalStateException("db unavailable"));
        assertThrows(IllegalStateException.class, () -> lifecycle().failQueued(10L, "exhausted"));
    }
}
