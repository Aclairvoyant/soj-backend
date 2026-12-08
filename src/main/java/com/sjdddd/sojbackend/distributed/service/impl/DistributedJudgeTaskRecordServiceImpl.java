package com.sjdddd.sojbackend.distributed.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import tools.jackson.databind.ObjectMapper;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeTaskRecord;
import com.sjdddd.sojbackend.distributed.service.DistributedJudgeTaskRecordService;
import com.sjdddd.sojbackend.mapper.DistributedJudgeTaskRecordMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * 分布式判题任务记录服务实现
 */
@Service
@Slf4j
public class DistributedJudgeTaskRecordServiceImpl extends ServiceImpl<DistributedJudgeTaskRecordMapper, DistributedJudgeTaskRecord>
        implements DistributedJudgeTaskRecordService {

    @Resource
    private ObjectMapper objectMapper;

    @Override
    public Long recordTaskStart(Long taskId, String nodeId, String language, String balanceStrategy) {
        // 默认为非比赛判题
        return recordTaskStart(taskId, nodeId, language, balanceStrategy, false);
    }

    @Override
    public Long recordTaskStart(Long taskId, String nodeId, String language, String balanceStrategy, boolean isContest) {
        DistributedJudgeTaskRecord record = this.getOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<DistributedJudgeTaskRecord>()
                .eq("taskId",taskId).eq("status",0).orderByDesc("createTime").last("LIMIT 1"));
        boolean pending = record != null;
        if (!pending) record = new DistributedJudgeTaskRecord();
        record.setTaskId(taskId);
        record.setNodeId(nodeId);
        record.setLanguage(language);
        record.setBalanceStrategy(balanceStrategy);
        record.setStartTime(new Date());
        record.setStatus(1); // 执行中
        if (!pending) record.setCreateTime(new Date());
        
        // 设置新字段 - 根据是否为比赛判题设置优先级
        record.setPriority(isContest ? "HIGH" : "MEDIUM");
        record.setProgress(0); // 初始进度为0
        record.setTaskDetails(buildTaskDetailsJson(taskId, language, balanceStrategy, nodeId, isContest));
        record.setIsDelete(0); // 未删除

        boolean saved = pending ? this.updateById(record) : this.save(record);
        if (saved) {
            log.info("记录分布式判题任务开始：taskId={}, nodeId={}, recordId={}, isContest={}, priority={}", 
                    taskId, nodeId, record.getId(), isContest, record.getPriority());
            return record.getId();
        } else {
            log.error("保存分布式判题任务记录失败：taskId={}, nodeId={}", taskId, nodeId);
            return null;
        }
    }

    @Override
    public void recordTaskComplete(Long recordId, Integer status, String errorMessage) {
        if (recordId == null) {
            return;
        }

        DistributedJudgeTaskRecord record = this.getById(recordId);
        if (record == null || Integer.valueOf(4).equals(record.getStatus())) {
            log.warn("找不到分布式判题任务记录：recordId={}", recordId);
            return;
        }

        Date endTime = new Date();
        record.setEndTime(endTime);
        record.setStatus(status);
        record.setErrorMessage(errorMessage);
        
        // 更新进度
        if (status == 2) {
            record.setProgress(100); // 成功完成设置进度为100%
        } else if (status == 3) {
            record.setProgress(0); // 失败时进度保持为0或根据实际情况设置
        }

        // 计算执行耗时
        if (record.getStartTime() != null) {
            long executeTime = endTime.getTime() - record.getStartTime().getTime();
            record.setExecuteTime((int) executeTime);
        }

        boolean updated = this.updateById(record);
        if (updated) {
            log.info("记录分布式判题任务完成：recordId={}, taskId={}, status={}, executeTime={}ms", 
                    recordId, record.getTaskId(), status, record.getExecuteTime());
        } else {
            log.error("更新分布式判题任务记录失败：recordId={}", recordId);
        }
    }

    @Override
    public void updateTaskStatus(Long recordId, Integer status) {
        if (recordId == null) {
            return;
        }

        DistributedJudgeTaskRecord record = new DistributedJudgeTaskRecord();
        record.setId(recordId);
        record.setStatus(status);

        boolean updated = this.updateById(record);
        if (updated) {
            log.debug("更新分布式判题任务状态：recordId={}, status={}", recordId, status);
        } else {
            log.warn("更新分布式判题任务状态失败：recordId={}", recordId);
        }
    }
    
    /**
     * 构建任务详情JSON
     */
    private String buildTaskDetailsJson(Long taskId, String language, String balanceStrategy, String nodeId, boolean isContest) {
        try {
            Map<String, Object> details = new HashMap<>();
            details.put("taskId", String.valueOf(taskId));
            details.put("language", language);
            details.put("balanceStrategy", balanceStrategy);
            details.put("assignedNodeId", nodeId);
            details.put("submissionTime", new Date().getTime());
            details.put("taskType", isContest ? "CONTEST_JUDGE" : "JUDGE");
            details.put("isContest", isContest);
            details.put("priority", isContest ? "HIGH" : "MEDIUM");
            
            return objectMapper.writeValueAsString(details);
        } catch (Exception e) {
            log.error("构建任务详情JSON失败：taskId={}", taskId, e);
            // 返回简单的JSON格式
            return String.format("{\"taskId\":%d,\"language\":\"%s\",\"nodeId\":\"%s\",\"isContest\":%s}", 
                    taskId, language, nodeId, isContest);
        }
    }
}