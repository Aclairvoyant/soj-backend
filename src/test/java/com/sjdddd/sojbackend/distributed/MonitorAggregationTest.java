package com.sjdddd.sojbackend.distributed;

import com.sjdddd.sojbackend.distributed.schedule.MonitorDataCollectTask;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedNodeMonitor;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MonitorAggregationTest {
    private DistributedNodeMonitor sample(int count) {
        var sample = new DistributedNodeMonitor(); sample.setTotalTasks(count); return sample;
    }
    @Test void cumulativeCountersUseDeltasAndRestartAtZero() {
        assertEquals(13, MonitorDataCollectTask.counterDelta(List.of(sample(105), sample(105), sample(2), sample(8)), sample(100), DistributedNodeMonitor::getTotalTasks));
        assertEquals(5, MonitorDataCollectTask.counterDelta(List.of(sample(1000), sample(1005)), null, DistributedNodeMonitor::getTotalTasks));
    }
    @Test void yesterdayWindowStartsAtShanghaiMidnight() {
        Date[] range = MonitorDataCollectTask.dayWindow(LocalDate.of(2026, 11, 30));
        assertEquals(Instant.parse("2026-11-29T16:00:00Z"), range[0].toInstant());
        assertEquals(Duration.ofDays(1).toMillis(), range[1].getTime() - range[0].getTime());
    }
}
