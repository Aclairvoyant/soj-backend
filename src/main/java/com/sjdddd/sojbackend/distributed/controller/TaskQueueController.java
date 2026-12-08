package com.sjdddd.sojbackend.distributed.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.distributed.model.dto.TaskListRequest;
import com.sjdddd.sojbackend.distributed.model.dto.TaskOperationRequest;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeTaskRecord;
import com.sjdddd.sojbackend.distributed.model.entity.TaskQueueConfig;
import com.sjdddd.sojbackend.distributed.model.vo.TaskQueueStats;
import com.sjdddd.sojbackend.distributed.service.DistributedBalanceConfigService;
import com.sjdddd.sojbackend.distributed.service.TaskQueueConfigService;
import com.sjdddd.sojbackend.distributed.service.TaskQueueService;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.mq.config.DynamicMqConfigManager;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;

/**
 * 任务队列管理接口
 */
@RestController
@RequestMapping("/distributed/task")
@Slf4j
@Tag(name = "任务队列管理")
public class TaskQueueController {

    @Resource
    private TaskQueueService taskQueueService;

    @Resource
    private TaskQueueConfigService taskQueueConfigService;

    @Resource
    private DistributedBalanceConfigService distributedBalanceConfigService;

    @Resource
    private DynamicMqConfigManager dynamicMqConfigManager;

    /**
     * 获取任务队列统计数据
     *
     * @param request 请求
     * @return 统计数据
     */
    @GetMapping("/queue/stats")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取任务队列统计数据")
    public BaseResponse<TaskQueueStats> getTaskQueueStats(HttpServletRequest request) {
        try {
            TaskQueueStats stats = taskQueueService.getTaskQueueStats();
            return ResultUtils.success(stats);
        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("获取任务队列统计数据失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取统计数据失败");
        }
    }

    /**
     * 分页获取任务列表
     *
     * @param taskListRequest 查询请求
     * @param request         请求
     * @return 任务列表
     */
    @PostMapping("/list")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "分页获取任务列表")
    public BaseResponse<Page<DistributedJudgeTaskRecord>> getTaskList(@RequestBody TaskListRequest taskListRequest,
                                                    HttpServletRequest request) {
        if (taskListRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请求参数不能为空");
        }

        try {
            Page<DistributedJudgeTaskRecord> taskPage = taskQueueService.getTaskList(taskListRequest);
            return ResultUtils.success(taskPage);
        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("获取任务列表失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取任务列表失败");
        }
    }

    /**
     * 暂停任务队列
     *
     * @param request 请求
     * @return 操作结果
     */
    @PostMapping("/queue/pause")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "暂停任务队列")
    public BaseResponse<String> pauseTaskQueue(HttpServletRequest request) {
        try {
            boolean result = taskQueueService.pauseTaskQueue();
            if (result) {
                return ResultUtils.success("任务队列已暂停");
            } else {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "暂停任务队列失败");
            }
        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("暂停任务队列失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "暂停任务队列失败");
        }
    }

    /**
     * 恢复任务队列
     *
     * @param request 请求
     * @return 操作结果
     */
    @PostMapping("/queue/resume")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "恢复任务队列")
    public BaseResponse<String> resumeTaskQueue(HttpServletRequest request) {
        try {
            boolean result = taskQueueService.resumeTaskQueue();
            if (result) {
                return ResultUtils.success("任务队列已恢复");
            } else {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "恢复任务队列失败");
            }
        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("恢复任务队列失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "恢复任务队列失败");
        }
    }

    /**
     * 清理已完成任务
     *
     * @param request 请求
     * @return 操作结果
     */
    @PostMapping("/queue/clear-completed")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "清理已完成任务")
    public BaseResponse<String> clearCompletedTasks(HttpServletRequest request) {
        try {
            int count = taskQueueService.clearCompletedTasks();
            return ResultUtils.success("成功清理" + count + "个已完成任务");
        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("清理已完成任务失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "清理已完成任务失败");
        }
    }

    /**
     * 取消任务
     *
     * @param taskOperationRequest 操作请求
     * @param request              请求
     * @return 操作结果
     */
    @PostMapping("/cancel")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "取消任务")
    public BaseResponse<String> cancelTask(@RequestBody TaskOperationRequest taskOperationRequest,
                                           HttpServletRequest request) {
        if (taskOperationRequest == null || taskOperationRequest.getTaskId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "任务ID不能为空");
        }

        try {
            boolean result = taskQueueService.cancelTask(taskOperationRequest.getTaskId());
            if (result) {
                return ResultUtils.success("任务已取消");
            } else {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "取消任务失败");
            }
        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("取消任务失败: taskId={}", taskOperationRequest.getTaskId(), e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "取消任务失败");
        }
    }

    /**
     * 重试任务
     *
     * @param taskOperationRequest 操作请求
     * @param request              请求
     * @return 操作结果
     */
    @PostMapping("/retry")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "重试任务")
    public BaseResponse<String> retryTask(@RequestBody TaskOperationRequest taskOperationRequest,
                                          HttpServletRequest request) {
        if (taskOperationRequest == null || taskOperationRequest.getTaskId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "任务ID不能为空");
        }

        try {
            boolean result = taskQueueService.retryTask(taskOperationRequest.getTaskId());
            if (result) {
                return ResultUtils.success("任务已重新排队");
            } else {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "重试任务失败");
            }
        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("重试任务失败: taskId={}", taskOperationRequest.getTaskId(), e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "重试任务失败");
        }
    }

    /**
     * 获取队列配置
     *
     * @param request 请求
     * @return 队列配置
     */
    @GetMapping("/queue/config")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取队列配置")
    public BaseResponse<TaskQueueConfig> getTaskQueueConfig(HttpServletRequest request) {
        try {
            TaskQueueConfig config = taskQueueConfigService.getCurrentConfig();
            return ResultUtils.success(config);
        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("获取队列配置失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取队列配置失败");
        }
    }

    /**
     * 更新队列配置
     *
     * @param config  队列配置
     * @param request 请求
     * @return 操作结果
     */
    @PostMapping("/queue/config")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "更新队列配置")
    public BaseResponse<String> updateTaskQueueConfig(@RequestBody TaskQueueConfig config,
                                                       HttpServletRequest request) {
        if (config == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置参数不能为空");
        }

        // 参数校验
        if (config.getMaxConcurrency() == null || config.getMaxConcurrency() < 1 || config.getMaxConcurrency() > 100) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "最大并发任务数必须在1-100之间");
        }

        if (config.getTaskTimeout() == null || config.getTaskTimeout() < 10 || config.getTaskTimeout() > 3600) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "任务超时时间必须在10-3600秒之间");
        }

        if (config.getMaxRetryCount() == null || config.getMaxRetryCount() < 0 || config.getMaxRetryCount() > 10) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "最大重试次数必须在0-10之间");
        }

        if (config.getRetentionDays() == null || config.getRetentionDays() < 1 || config.getRetentionDays() > 365) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "任务记录保留天数必须在1-365之间");
        }

        try {
            boolean result = taskQueueConfigService.updateConfig(config);
            if (result) {
                log.info("队列配置更新成功，正在同步到MQ运行时配置");
                // 同步配置到DistributedBalanceConfig，使MQ消费者能够动态读取
                // The transactional configuration service synchronizes both tables.
                return ResultUtils.success("队列配置更新成功");
            } else {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "更新队列配置失败");
            }
        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("更新队列配置失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "更新队列配置失败");
        }
    }

    /**
     * 获取MQ运行时配置
     *
     * @param request 请求
     * @return MQ配置
     */
    @GetMapping("/mq/config")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取MQ运行时配置")
    public BaseResponse<Object> getMqRuntimeConfig(HttpServletRequest request) {
        try {
            // 构建配置对象
            Object mqConfig = java.util.Map.of("status",dynamicMqConfigManager.getQueueStatus(),"maxConcurrency",dynamicMqConfigManager.getMaxConcurrency(),
                "taskTimeout",dynamicMqConfigManager.getTaskTimeout(),"maxRetry",dynamicMqConfigManager.getMaxRetry(),"isRunning",dynamicMqConfigManager.isQueueRunning());
            
            log.info("获取MQ运行时配置成功");
            return ResultUtils.success(mqConfig);
        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("获取MQ运行时配置失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "获取MQ运行时配置失败");
        }
    }

    /**
     * 更新MQ运行时配置
     *
     * @param configMap 配置参数
     * @param request   请求
     * @return 操作结果
     */
    @PostMapping("/mq/config")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "更新MQ运行时配置")
    @org.springframework.transaction.annotation.Transactional(rollbackFor=Exception.class)
    public BaseResponse<String> updateMqRuntimeConfig(@RequestBody java.util.Map<String, Object> configMap,
                                                      HttpServletRequest request) {
        if (configMap == null || configMap.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置参数不能为空");
        }

        try {
            boolean hasUpdates = false;
            StringBuilder resultMessage = new StringBuilder("更新结果: ");

            // 更新最大并发数
            if (configMap.containsKey("maxConcurrency")) {
                Integer maxConcurrency = parseInteger(configMap.get("maxConcurrency"));
                if (maxConcurrency != null && maxConcurrency >= 1 && maxConcurrency <= 100) {
                    distributedBalanceConfigService.saveOrUpdateConfig(
                        "task_queue_max_concurrency", String.valueOf(maxConcurrency),
                        "task_queue", "任务队列最大并发数");
                    hasUpdates = true;
                    resultMessage.append("并发数=").append(maxConcurrency).append(" ");
                } else {
                    throw new BusinessException(ErrorCode.PARAMS_ERROR, "最大并发数必须在1-100之间");
                }
            }

            // 更新超时时间
            if (configMap.containsKey("taskTimeout")) {
                Integer taskTimeout = parseInteger(configMap.get("taskTimeout"));
                if (taskTimeout != null && taskTimeout >= 10 && taskTimeout <= 3600) {
                    distributedBalanceConfigService.saveOrUpdateConfig(
                        "task_queue_timeout", String.valueOf(taskTimeout),
                        "task_queue", "任务队列超时时间(秒)");
                    hasUpdates = true;
                    resultMessage.append("超时=").append(taskTimeout).append("s ");
                } else {
                    throw new BusinessException(ErrorCode.PARAMS_ERROR, "超时时间必须在10-3600秒之间");
                }
            }

            // 更新最大重试次数
            if (configMap.containsKey("maxRetry")) {
                Integer maxRetry = parseInteger(configMap.get("maxRetry"));
                if (maxRetry != null && maxRetry >= 0 && maxRetry <= 10) {
                    distributedBalanceConfigService.saveOrUpdateConfig(
                        "task_queue_max_retry", String.valueOf(maxRetry),
                        "task_queue", "任务队列最大重试次数");
                    hasUpdates = true;
                    resultMessage.append("重试=").append(maxRetry).append(" ");
                } else {
                    throw new BusinessException(ErrorCode.PARAMS_ERROR, "最大重试次数必须在0-10之间");
                }
            }

            if (hasUpdates) {
                log.info("MQ运行时配置更新成功: {}", resultMessage.toString());
                dynamicMqConfigManager.logCurrentConfig();
                return ResultUtils.success(resultMessage.toString());
            } else {
                return ResultUtils.success("无配置变更");
            }

        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("更新MQ运行时配置失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "更新MQ运行时配置失败: " + e.getMessage());
        }
    }

    /**
     * 重置MQ配置到默认值
     *
     * @param request 请求
     * @return 操作结果
     */
    @PostMapping("/mq/config/reset")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "重置MQ配置到默认值")
    public BaseResponse<String> resetMqConfigToDefault(HttpServletRequest request) {
        try {
            dynamicMqConfigManager.resetDefaultConfigs();
            log.info("MQ配置已重置为默认值");
            dynamicMqConfigManager.logCurrentConfig();
            return ResultUtils.success("MQ配置已重置为默认值");
        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("重置MQ配置失败", e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "重置MQ配置失败");
        }
    }

    /**
     * 同步TaskQueueConfig到DistributedBalanceConfig
     */
    private static Integer parseInteger(Object value) {
        try {return value==null?null:new java.math.BigDecimal(value.toString()).intValueExact();}
        catch (RuntimeException e) {throw new BusinessException(ErrorCode.PARAMS_ERROR,"配置必须为整数");}
    }
    private void syncConfigToDistributedBalance(TaskQueueConfig config) {
        try {
            if (config.getMaxConcurrency() != null) {
                distributedBalanceConfigService.saveOrUpdateConfig(
                    "task_queue_max_concurrency", String.valueOf(config.getMaxConcurrency()),
                    "task_queue", "任务队列最大并发数");
            }

            if (config.getTaskTimeout() != null) {
                distributedBalanceConfigService.saveOrUpdateConfig(
                    "task_queue_timeout", String.valueOf(config.getTaskTimeout()),
                    "task_queue", "任务队列超时时间(秒)");
            }

            if (config.getMaxRetryCount() != null) {
                distributedBalanceConfigService.saveOrUpdateConfig(
                    "task_queue_max_retry", String.valueOf(config.getMaxRetryCount()),
                    "task_queue", "任务队列最大重试次数");
            }

            log.info("任务队列配置已同步到分布式配置系统");
        } catch (BusinessException e) { throw e; } catch (Exception e) {
            log.error("同步配置到分布式配置系统失败", e);
            // 不抛异常，避免影响主要功能
        }
    }
}