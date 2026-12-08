package com.sjdddd.sojbackend.distributed;

import com.sjdddd.sojbackend.config.MyBatisPlusMetaObjectHandler;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.mapper.*;
import org.apache.ibatis.annotations.*;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.junit.jupiter.api.Test;
import java.util.Date;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PersistenceContractTest {
    @Test void updateOverwritesExistingTimestamp() {
        var node = new DistributedJudgeNode();
        node.setUpdateTime(new Date(1));
        new MyBatisPlusMetaObjectHandler().updateFill(SystemMetaObject.forObject(node));
        assertTrue(node.getUpdateTime().getTime() > 1);
    }
    @Test void mutationsUseDmlAndBoundIds() throws Exception {
        assertNotNull(DistributedNodeMonitorMapper.class.getMethod("deleteBeforeTime", Date.class).getAnnotation(Delete.class));
        assertNotNull(DistributedNodePerformanceDailyMapper.class.getMethod("deleteBeforeDate", Date.class).getAnnotation(Delete.class));
        String sql = String.join("", DistributedSystemAlertMapper.class.getMethod("batchUpdateAlertStatus", List.class, Integer.class, Long.class, String.class).getAnnotation(Update.class).value());
        assertFalse(sql.contains("${"));
        assertTrue(sql.contains("#{id}"));
    }
}
