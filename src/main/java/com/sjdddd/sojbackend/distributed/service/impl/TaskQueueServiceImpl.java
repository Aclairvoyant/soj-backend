package com.sjdddd.sojbackend.distributed.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.distributed.model.dto.TaskListRequest;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeTaskRecord;
import com.sjdddd.sojbackend.distributed.model.vo.TaskQueueStats;
import com.sjdddd.sojbackend.distributed.service.DistributedBalanceConfigService;
import com.sjdddd.sojbackend.distributed.service.TaskQueueService;
import com.sjdddd.sojbackend.mapper.DistributedJudgeTaskRecordMapper;
import com.sjdddd.sojbackend.mq.DynamicCodeMqConsumer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.Date;
import java.util.List;

/**
 * 任务队列管理服务实现
 * 使用现有的 DistributedJudgeTaskRecord 实体，避免重复表设计
 */
@Service
@Slf4j
public class TaskQueueServiceImpl extends ServiceImpl<DistributedJudgeTaskRecordMapper, DistributedJudgeTaskRecord> implements TaskQueueService {

    @Resource
    private DistributedBalanceConfigService distributedBalanceConfigService;

    @Resource
    private DynamicCodeMqConsumer dynamicCodeMqConsumer;

    @Resource private com.sjdddd.sojbackend.service.QuestionSubmitService questionSubmitService;
    @Resource private com.sjdddd.sojbackend.service.ContestSubmissionService contestSubmissionService;
    @Resource private com.sjdddd.sojbackend.mq.CodeMqProducer producer;
    @Resource private org.springframework.transaction.PlatformTransactionManager transactionManager;
    private DistributedJudgeTaskRecord resolveTask(Long id) {
        var record=this.getById(id);
        return record!=null?record:this.getOne(new QueryWrapper<DistributedJudgeTaskRecord>().eq("taskId",id).orderByDesc("createTime").last("LIMIT 1"));
    }
    private boolean contest(DistributedJudgeTaskRecord task) {return task.getTaskDetails()!=null && Boolean.TRUE.equals(cn.hutool.json.JSONUtil.parseObj(task.getTaskDetails()).getBool("isContest"));}
    private void updateSubmission(DistributedJudgeTaskRecord task,int status) {
        boolean updated;
        if(contest(task)) updated=contestSubmissionService.update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<com.sjdddd.sojbackend.model.entity.ContestSubmission>()
            .eq("id",task.getTaskId()).in(status==4,"status",0,1).set("status",status).set("judgeInfo",status==0?"{}":"{\"message\":\"Cancelled\"}"));
        else updated=questionSubmitService.update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<com.sjdddd.sojbackend.model.entity.QuestionSubmit>()
            .eq("id",task.getTaskId()).in(status==4,"status",0,1).set("status",status).set("judgeInfo",status==0?"{}":"{\"message\":\"Cancelled\"}"));
        if(!updated) throw new IllegalStateException("提交状态更新失败");
    }
    private static final String QUEUE_STATUS_KEY = "task_queue_status";
    private static final String STATUS_RUNNING = "RUNNING";
    private static final String STATUS_PAUSED = "PAUSED";
    private static final String STATUS_ERROR = "ERROR";

    @Override
    public TaskQueueStats getTaskQueueStats() {
        TaskQueueStats stats = new TaskQueueStats();
        
        try {
            // 查询各状态任务数量（使用数字状态码）
            // 0-排队, 1-执行中, 2-成功, 3-失败
            QueryWrapper<DistributedJudgeTaskRecord> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", 0); // PENDING
            stats.setPendingCount(this.count(queryWrapper));

            queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", 1); // RUNNING
            stats.setRunningCount(this.count(queryWrapper));

            queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", 2); // COMPLETED
            stats.setCompletedCount(this.count(queryWrapper));

            queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", 3); // FAILED
            stats.setFailedCount(this.count(queryWrapper));

            // 获取队列状态
            stats.setStatus(getQueueStatus());

            // 从动态消费者获取实时并发信息
            if (dynamicCodeMqConsumer != null) {
                // 设置当前活跃任务数和最大并发数
                int activeCount = dynamicCodeMqConsumer.getActiveTaskCount();
                int maxConcurrency = dynamicCodeMqConsumer.getMaxConcurrency();
                
                // 可以使用现有字段或扩展统计信息
                // Database RUNNING count includes workers on all backend instances. // 使用活跃任务数作为运行中任务数
                log.debug("动态MQ统计 - 活跃任务: {}, 最大并发: {}", activeCount, maxConcurrency);
            }

            // 计算吞吐量（最近1小时完成的任务）
            queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", 2); // COMPLETED
            queryWrapper.gt("endTime", new Date(System.currentTimeMillis() - 60 * 60 * 1000));
            Long recentCompletedCount = this.count(queryWrapper);
            stats.setThroughput(recentCompletedCount / 60.0);

            // 计算平均等待时间
            Double avgWaitTime = calculateAverageWaitTime();
            stats.setAvgWaitTime(avgWaitTime != null ? avgWaitTime : 0.0);

            // 计算平均处理时间
            Double avgProcessTime = calculateAverageProcessTime();
            stats.setAvgProcessTime(avgProcessTime != null ? avgProcessTime : 0.0);

        } catch (Exception e) {
            log.error("获取任务队列统计数据失败", e);
            // 返回默认值
            stats.setPendingCount(0L);
            stats.setRunningCount(0L);
            stats.setCompletedCount(0L);
            stats.setFailedCount(0L);
            stats.setStatus(STATUS_ERROR);
            stats.setThroughput(0.0);
            stats.setAvgWaitTime(0.0);
            stats.setAvgProcessTime(0.0);
        }

        return stats;
    }

    @Override
    public Page<DistributedJudgeTaskRecord> getTaskList(TaskListRequest request) {
        int current = request.getCurrent() != null && request.getCurrent() > 0 ? request.getCurrent() : 1;
        int size = request.getSize() != null && request.getSize() > 0 && request.getSize() <= 50 ? request.getSize() : 20;

        QueryWrapper<DistributedJudgeTaskRecord> queryWrapper = new QueryWrapper<>();

        // 状态过滤 - 转换字符串状态为数字状态码
        if (StringUtils.isNotBlank(request.getStatus())) {
            Integer statusCode = convertStatusToCode(request.getStatus());
            if (statusCode != null) {
                queryWrapper.eq("status", statusCode);
            }
        }
        
        if (StringUtils.isNotBlank(request.getPriority())) {
            queryWrapper.eq("priority", request.getPriority());
        }
        
        if (StringUtils.isNotBlank(request.getNodeId())) {
            queryWrapper.eq("nodeId", request.getNodeId()); // 注意：使用原表字段名 nodeId
        }

        queryWrapper.ge(request.getStartTime()!=null,"createTime",request.getStartTime());
        queryWrapper.le(request.getEndTime()!=null,"createTime",request.getEndTime());
        queryWrapper.eq(StringUtils.isNotBlank(request.getLanguage()),"language",request.getLanguage());
        queryWrapper.orderByDesc("createTime");

        return this.page(new Page<>(current, size), queryWrapper);
    }

    /**
     * 转换前端状态字符串为数据库状态码
     */
    private Integer convertStatusToCode(String status) {
        if (status == null) return null;
        switch (status.toUpperCase()) {
            case "PENDING": return 0;
            case "RUNNING": return 1;
            case "COMPLETED": return 2;
            case "FAILED": return 3;
            case "CANCELLED": return 4;
            case "0": case "1": case "2": case "3": case "4": return Integer.parseInt(status);
            default: return null;
        }
    }

    @Override
    public boolean pauseTaskQueue() {
        try {
            boolean result = setQueueStatus(STATUS_PAUSED);
            if (result) {
                log.info("任务队列已暂停 - 新消息将被拒绝并重新入队");
                // 记录当前活跃任务数
                if (dynamicCodeMqConsumer != null) {
                    int activeCount = dynamicCodeMqConsumer.getActiveTaskCount();
                    log.info("当前仍有 {} 个任务正在执行", activeCount);
                }
            }
            return result;
        } catch (Exception e) {
            log.error("暂停任务队列失败", e);
            return false;
        }
    }

    @Override
    public boolean resumeTaskQueue() {
        try {
            boolean result = setQueueStatus(STATUS_RUNNING);
            if (result) {
                log.info("任务队列已恢复 - 开始接收新的消息");
                // 记录最大并发配置
                if (dynamicCodeMqConsumer != null) {
                    int maxConcurrency = dynamicCodeMqConsumer.getMaxConcurrency();
                    log.info("当前最大并发数: {}", maxConcurrency);
                }
            }
            return result;
        } catch (Exception e) {
            log.error("恢复任务队列失败", e);
            return false;
        }
    }

    @Override
    public int clearCompletedTasks() {
        try {
            QueryWrapper<DistributedJudgeTaskRecord> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", 2); // COMPLETED
            
            return this.baseMapper.delete(queryWrapper);
        } catch (Exception e) {
            log.error("清理已完成任务失败", e);
            return 0;
        }
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor=Exception.class)
    public boolean cancelTask(Long taskId) {
        var task=resolveTask(taskId);
        if(task==null || (task.getStatus()!=0 && task.getStatus()!=1)) return false;
        boolean updated=this.update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<DistributedJudgeTaskRecord>()
            .eq("id",task.getId()).in("status",0,1).set("status",4).set("endTime",new Date()).set("errorMessage","任务已取消"));
        if(!updated) return false;
        updateSubmission(task,4);
        String key = (contest(task) ? "contest:" : "normal:") + task.getTaskId();
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
            new org.springframework.transaction.support.TransactionSynchronization() {
                @Override public void afterCommit() { dynamicCodeMqConsumer.cancelTask(key); }
            });
        return true;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor=Exception.class)
    public boolean retryTask(Long taskId) {
        var task=resolveTask(taskId);
        if(task==null || task.getStatus()!=3) return false;
        if(!this.update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<DistributedJudgeTaskRecord>()
            .eq("id",task.getId()).eq("status",3).set("status",0).set("progress",0).set("startTime",null)
            .set("endTime",null).set("executeTime",null).set("errorMessage",null).set("createTime",new Date()))) return false;
        updateSubmission(task,0);
        boolean isContest=contest(task);
        dynamicCodeMqConsumer.clearCancellation((isContest?"contest:":"normal:")+task.getTaskId());
        // Publish after commit so the consumer can claim WAITING immediately.
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization() {
            @Override public void afterCommit() {try {producer.sendMessage(isContest?com.sjdddd.sojbackend.constant.MqConstant.CONTEST_CODE_EXCHANGE_NAME:com.sjdddd.sojbackend.constant.MqConstant.CODE_EXCHANGE_NAME,
                isContest?com.sjdddd.sojbackend.constant.MqConstant.CONTEST_CODE_ROUTING_KEY:com.sjdddd.sojbackend.constant.MqConstant.CODE_ROUTING_KEY,String.valueOf(task.getTaskId()));}
                catch(RuntimeException e) {
                    // afterCommit still has transaction resources bound; persist recovery in a new transaction.
                    var recovery=new org.springframework.transaction.support.TransactionTemplate(transactionManager);
                    recovery.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                    recovery.executeWithoutResult(state -> {
                        update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<DistributedJudgeTaskRecord>()
                            .eq("id",task.getId()).eq("status",0).set("status",3).set("endTime",new Date()).set("errorMessage","重新投递失败"));
                        if(isContest) contestSubmissionService.update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<com.sjdddd.sojbackend.model.entity.ContestSubmission>()
                            .eq("id",task.getTaskId()).eq("status",0).set("status",3).set("judgeInfo","{\"message\":\"System Error\"}"));
                        else questionSubmitService.update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<com.sjdddd.sojbackend.model.entity.QuestionSubmit>()
                            .eq("id",task.getTaskId()).eq("status",0).set("status",3).set("judgeInfo","{\"message\":\"System Error\"}"));
                    });
                    throw e;
                }
            }
        });
        return true;
    }

    @Override
    public String getQueueStatus() {
        try {
            String status = distributedBalanceConfigService.getConfigValue(QUEUE_STATUS_KEY);
            return StringUtils.isNotBlank(status) ? status : STATUS_RUNNING;
        } catch (Exception e) {
            log.error("获取队列状态失败", e);
            return STATUS_ERROR;
        }
    }

    @Override
    public boolean setQueueStatus(String status) {
        try {
            return distributedBalanceConfigService.saveOrUpdateConfig(QUEUE_STATUS_KEY, status, "task_queue", "任务队列状态");
        } catch (Exception e) {
            log.error("设置队列状态失败: status={}", status, e);
            return false;
        }
    }

    /**
     * 计算平均等待时间（秒）
     */
    private Double calculateAverageWaitTime() {
        try {
            // 查询最近完成的任务，计算从创建到开始的平均时间
            QueryWrapper<DistributedJudgeTaskRecord> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", 2); // COMPLETED
            queryWrapper.isNotNull("startTime");
            queryWrapper.gt("endTime", new Date(System.currentTimeMillis() - 24 * 60 * 60 * 1000)); // 最近24小时
            queryWrapper.orderByDesc("endTime").last("LIMIT 100"); // 限制查询数量

            List<DistributedJudgeTaskRecord> tasks = this.list(queryWrapper);
            if (tasks.isEmpty()) {
                return 0.0;
            }

            long totalWaitTime = 0;
            int validCount = 0;
            
            for (DistributedJudgeTaskRecord task : tasks) {
                if (task.getCreateTime() != null && task.getStartTime() != null) {
                    long waitTime = task.getStartTime().getTime() - task.getCreateTime().getTime();
                    if (waitTime >= 0) {
                        totalWaitTime += waitTime;
                        validCount++;
                    }
                }
            }

            return validCount > 0 ? (double) totalWaitTime / (validCount * 1000) : 0.0;
        } catch (Exception e) {
            log.error("计算平均等待时间失败", e);
            return null;
        }
    }

    /**
     * 计算平均处理时间（秒）
     */
    private Double calculateAverageProcessTime() {
        try {
            // 查询最近完成的任务，计算从开始到结束的平均时间
            QueryWrapper<DistributedJudgeTaskRecord> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("status", 2); // COMPLETED
            queryWrapper.isNotNull("startTime");
            queryWrapper.isNotNull("endTime");
            queryWrapper.gt("endTime", new Date(System.currentTimeMillis() - 24 * 60 * 60 * 1000)); // 最近24小时
            queryWrapper.orderByDesc("endTime").last("LIMIT 100"); // 限制查询数量

            List<DistributedJudgeTaskRecord> tasks = this.list(queryWrapper);
            if (tasks.isEmpty()) {
                return 0.0;
            }

            long totalProcessTime = 0;
            int validCount = 0;
            
            for (DistributedJudgeTaskRecord task : tasks) {
                if (task.getStartTime() != null && task.getEndTime() != null) {
                    long processTime = task.getEndTime().getTime() - task.getStartTime().getTime();
                    if (processTime >= 0) {
                        totalProcessTime += processTime;
                        validCount++;
                    }
                }
            }

            return validCount > 0 ? (double) totalProcessTime / (validCount * 1000) : 0.0;
        } catch (Exception e) {
            log.error("计算平均处理时间失败", e);
            return null;
        }
    }
}
