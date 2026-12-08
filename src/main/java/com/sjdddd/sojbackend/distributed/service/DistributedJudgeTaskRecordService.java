package com.sjdddd.sojbackend.distributed.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeTaskRecord;

/**
 * 分布式判题任务记录服务
 */
public interface DistributedJudgeTaskRecordService extends IService<DistributedJudgeTaskRecord> {

    /**
     * 记录任务开始
     * @param taskId 任务ID
     * @param nodeId 节点ID
     * @param language 编程语言
     * @param balanceStrategy 负载均衡策略
     * @return 记录ID
     */
    Long recordTaskStart(Long taskId, String nodeId, String language, String balanceStrategy);

    /**
     * 记录任务开始（支持指定是否为比赛判题）
     * @param taskId 任务ID
     * @param nodeId 节点ID
     * @param language 编程语言
     * @param balanceStrategy 负载均衡策略
     * @param isContest 是否为比赛判题
     * @return 记录ID
     */
    Long recordTaskStart(Long taskId, String nodeId, String language, String balanceStrategy, boolean isContest);

    /**
     * 记录任务完成
     * @param recordId 记录ID
     * @param status 最终状态
     * @param errorMessage 错误信息（如果有）
     */
    void recordTaskComplete(Long recordId, Integer status, String errorMessage);

    /**
     * 更新任务状态
     * @param recordId 记录ID
     * @param status 状态
     */
    void updateTaskStatus(Long recordId, Integer status);
}