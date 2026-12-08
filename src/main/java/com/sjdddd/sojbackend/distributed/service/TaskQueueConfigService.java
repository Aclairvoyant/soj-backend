package com.sjdddd.sojbackend.distributed.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.sjdddd.sojbackend.distributed.model.entity.TaskQueueConfig;

/**
 * 任务队列配置服务接口
 */
public interface TaskQueueConfigService extends IService<TaskQueueConfig> {

    /**
     * 获取当前有效的队列配置
     *
     * @return 队列配置
     */
    TaskQueueConfig getCurrentConfig();

    /**
     * 更新队列配置
     *
     * @param config 新配置
     * @return 操作结果
     */
    boolean updateConfig(TaskQueueConfig config);
}