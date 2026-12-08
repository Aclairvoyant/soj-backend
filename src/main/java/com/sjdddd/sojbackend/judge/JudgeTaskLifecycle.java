package com.sjdddd.sojbackend.judge;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeTaskRecord;
import com.sjdddd.sojbackend.mapper.DistributedJudgeTaskRecordMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.Date;
import java.util.Map;

@Component
@Slf4j
public class JudgeTaskLifecycle {
    @Resource private DistributedJudgeTaskRecordMapper mapper;
    @Value("${distributed.judge.enabled:false}") private boolean enabled;

    public void enqueue(Long id, String language, boolean contest) {
        if (!enabled) return;
        var record = new DistributedJudgeTaskRecord();
        record.setTaskId(id); record.setNodeId(""); record.setLanguage(language);
        record.setBalanceStrategy("pending"); record.setStatus(0);
        record.setPriority(contest ? "HIGH" : "MEDIUM"); record.setProgress(0);
        record.setCreateTime(new Date()); record.setIsDelete(0);
        record.setTaskDetails(JSONUtil.toJsonStr(Map.of("taskId", id.toString(), "isContest", contest)));
        try { mapper.insert(record); }
        catch (RuntimeException e) { log.error("创建排队审计失败: {}", id, e); }
    }

    /** 没有到达调度器的死信也必须结束排队记录；终态记录不会被覆盖。 */
    public void failQueued(Long id, String reason) {
        if (!enabled) return;
        mapper.update(null, new UpdateWrapper<DistributedJudgeTaskRecord>()
                .eq("taskId", id).in("status", 0, 1)
                .set("status", 3).set("endTime", new Date()).set("errorMessage", reason));
    }
}
