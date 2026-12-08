package com.sjdddd.sojbackend.distributed.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.IService;
import com.sjdddd.sojbackend.distributed.model.dto.TaskListRequest;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeTaskRecord;
import com.sjdddd.sojbackend.distributed.model.vo.TaskQueueStats;

/**
 * 任务队列管理服务接口
 * 使用现有的 DistributedJudgeTaskRecord 实体，避免重复表设计
 */
public interface TaskQueueService extends IService<DistributedJudgeTaskRecord> {

    /**
     * 获取任务队列统计数据
     *
     * @return 统计数据
     */
    TaskQueueStats getTaskQueueStats();

    /**
     * 分页获取任务列表
     *
     * @param request 查询请求
     * @return 任务分页列表
     */
    Page<DistributedJudgeTaskRecord> getTaskList(TaskListRequest request);

    /**
     * 暂停任务队列
     *
     * @return 操作结果
     */
    boolean pauseTaskQueue();

    /**
     * 恢复任务队列
     *
     * @return 操作结果
     */
    boolean resumeTaskQueue();

    /**
     * 清理已完成任务
     *
     * @return 清理的任务数量
     */
    int clearCompletedTasks();

    /**
     * 取消任务
     *
     * @param taskId 任务ID
     * @return 操作结果
     */
    boolean cancelTask(Long taskId);

    /**
     * 重试任务
     *
     * @param taskId 任务ID
     * @return 操作结果
     */
    boolean retryTask(Long taskId);

    /**
     * 获取队列当前状态
     *
     * @return 队列状态：RUNNING, PAUSED, ERROR
     */
    String getQueueStatus();

    /**
     * 设置队列状态
     *
     * @param status 队列状态
     * @return 操作结果
     */
    boolean setQueueStatus(String status);
}