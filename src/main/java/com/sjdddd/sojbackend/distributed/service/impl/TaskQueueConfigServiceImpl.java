package com.sjdddd.sojbackend.distributed.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.distributed.model.entity.TaskQueueConfig;
import com.sjdddd.sojbackend.distributed.service.TaskQueueConfigService;
import com.sjdddd.sojbackend.mapper.TaskQueueConfigMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 任务队列配置服务实现
 */
@Service
@Slf4j
public class TaskQueueConfigServiceImpl extends ServiceImpl<TaskQueueConfigMapper, TaskQueueConfig> implements TaskQueueConfigService {

    @jakarta.annotation.Resource private com.sjdddd.sojbackend.distributed.service.DistributedBalanceConfigService balanceConfigService;

    @Override
    public TaskQueueConfig getCurrentConfig() {
        try {
            QueryWrapper<TaskQueueConfig> queryWrapper = new QueryWrapper<>();
            queryWrapper.eq("isEnabled", 1);
            queryWrapper.orderByDesc("createTime");
            queryWrapper.last("LIMIT 1");
            
            TaskQueueConfig config = this.getOne(queryWrapper);
            
            if (config == null) {
                // 返回默认配置
                config = createDefaultConfig();
                log.info("返回默认任务队列配置");
            }
            
            return config;
        } catch (Exception e) {
            log.error("获取任务队列配置失败", e);
            return createDefaultConfig();
        }
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor=Exception.class)
    public boolean updateConfig(TaskQueueConfig config) {
        if (config==null || !("AUTO".equals(config.getCleanupStrategy()) || "MANUAL".equals(config.getCleanupStrategy())))
            throw new com.sjdddd.sojbackend.exception.BusinessException(com.sjdddd.sojbackend.common.ErrorCode.PARAMS_ERROR,"清理策略须为 AUTO 或 MANUAL");
        try {
            // 先禁用所有现有配置
            QueryWrapper<TaskQueueConfig> updateWrapper = new QueryWrapper<>();
            updateWrapper.eq("isEnabled", 1);
            
            TaskQueueConfig disableConfig = new TaskQueueConfig();
            disableConfig.setIsEnabled(0);
            this.update(disableConfig, updateWrapper);
            
            // 插入新配置
            config.setId(null); // 确保插入而不是更新
            config.setIsEnabled(1);
            
            boolean result = this.save(config);
            if (result) {
                log.info("任务队列配置更新成功");
            }
            if (!result) throw new IllegalStateException("保存队列配置失败");
            balanceConfigService.saveOrUpdateConfig("task_queue_max_concurrency",String.valueOf(config.getMaxConcurrency()),"task_queue","并发数");
            balanceConfigService.saveOrUpdateConfig("task_queue_timeout",String.valueOf(config.getTaskTimeout()),"task_queue","超时秒数");
            balanceConfigService.saveOrUpdateConfig("task_queue_max_retry",String.valueOf(config.getMaxRetryCount()),"task_queue","重试次数");
            return result;
        } catch (Exception e) {
            log.error("更新任务队列配置失败", e);
            throw new IllegalStateException("更新队列配置失败",e);
        }
    }

    /**
     * 创建默认配置
     */
    private TaskQueueConfig createDefaultConfig() {
        TaskQueueConfig config = new TaskQueueConfig();
        config.setMaxConcurrency(10);
        config.setTaskTimeout(300);
        config.setMaxRetryCount(3);
        config.setCleanupStrategy("AUTO");
        config.setRetentionDays(7);
        config.setIsEnabled(1);
        return config;
    }
}