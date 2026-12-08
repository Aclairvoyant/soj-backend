package com.sjdddd.sojbackend.distributed.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.DeleteRequest;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.distributed.model.dto.NodeQueryRequest;
import com.sjdddd.sojbackend.distributed.model.dto.NodeRegisterRequest;
import com.sjdddd.sojbackend.distributed.model.dto.NodeUpdateRequest;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.model.enums.NodeStatusEnum;
import com.sjdddd.sojbackend.distributed.model.vo.JudgeNodeVO;
import com.sjdddd.sojbackend.distributed.service.DistributedJudgeNodeService;
import com.sjdddd.sojbackend.distributed.registry.JudgeNodeRegistry;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.enums.UserRoleEnum;
import com.sjdddd.sojbackend.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;


/**
 * 分布式判题节点管理接口
 */
@RestController
@RequestMapping("/distributed/node")
@Slf4j
@Tag(name = "分布式判题节点管理")
public class DistributedJudgeNodeController {

    @Value("${sandbox.auth-header:X-Sandbox-Auth}")
    private String sandboxAuthHeader = "X-Sandbox-Auth";

    @Resource
    private DistributedJudgeNodeService distributedJudgeNodeService;

    @org.springframework.beans.factory.annotation.Autowired(required=false)
    private JudgeNodeRegistry judgeNodeRegistry;

    @Resource private com.sjdddd.sojbackend.distributed.client.RemoteJudgeClient remoteJudgeClient;

    @Resource
    private UserService userService;

    @Value("${sandbox.auth-secret:}")
    private String sandboxAuthSecret;

    @PostMapping("/ping")
    @AuthCheck(mustRole=UserConstant.SUPER_ADMIN_ROLE)
    public BaseResponse<Boolean> pingNode(@RequestParam String nodeId) {
        var node=distributedJudgeNodeService.getOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<DistributedJudgeNode>().eq("nodeId",nodeId));
        return ResultUtils.success(node!=null && remoteJudgeClient.checkHealth(node));
    }

    /**
     * 创建节点
     *
     * @param nodeRegisterRequest 节点注册请求
     * @param request             请求
     * @return 节点id
     */
    @PostMapping("/add")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "创建节点")
    public BaseResponse<Long> addNode(@RequestBody @Valid NodeRegisterRequest nodeRegisterRequest, HttpServletRequest request) {
        if (nodeRegisterRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        long newNodeId = distributedJudgeNodeService.registerNode(nodeRegisterRequest);
        return ResultUtils.success(newNodeId);
    }

    /**
     * 删除节点
     *
     * @param deleteRequest 删除请求
     * @param request       请求
     * @return 是否成功
     */
    @PostMapping("/delete")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "删除节点")
    public BaseResponse<Boolean> deleteNode(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        long id = deleteRequest.getId();
        // 判断是否存在
        DistributedJudgeNode oldNode = distributedJudgeNodeService.getById(id);
        ThrowUtils.throwIf(oldNode == null, ErrorCode.NOT_FOUND_ERROR);
        boolean b = distributedJudgeNodeService.deleteNode(id);
        return ResultUtils.success(b);
    }

    /**
     * 更新节点
     *
     * @param nodeUpdateRequest 节点更新请求
     * @param request           请求
     * @return 是否成功
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "更新节点")
    public BaseResponse<Boolean> updateNode(@RequestBody @Valid NodeUpdateRequest nodeUpdateRequest, HttpServletRequest request) {
        if (nodeUpdateRequest == null || nodeUpdateRequest.getId() == null || nodeUpdateRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        boolean result = distributedJudgeNodeService.updateNode(nodeUpdateRequest);
        return ResultUtils.success(result);
    }

    /**
     * 根据 id 获取节点
     *
     * @param id      节点id
     * @param request 请求
     * @return 节点信息
     */
    @GetMapping("/get")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "根据id获取节点")
    public BaseResponse<JudgeNodeVO> getNodeById(long id, HttpServletRequest request) {
        if (id <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        DistributedJudgeNode distributedJudgeNode = distributedJudgeNodeService.getById(id);
        if (distributedJudgeNode == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR);
        }
        return ResultUtils.success(distributedJudgeNodeService.getNodeVO(distributedJudgeNode, request));
    }

    /**
     * 分页获取节点列表（仅管理员）
     *
     * @param nodeQueryRequest 查询请求
     * @param request          请求
     * @return 节点列表
     */
    @PostMapping("/list/page")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "分页获取节点列表")
    public BaseResponse<Page<JudgeNodeVO>> listNodeByPage(@RequestBody NodeQueryRequest nodeQueryRequest,
                                                          HttpServletRequest request) {
        if(nodeQueryRequest==null)throw new BusinessException(ErrorCode.PARAMS_ERROR);
        long current = nodeQueryRequest.getCurrent();
        long size = nodeQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(current<1 || size<1 || size>20, ErrorCode.PARAMS_ERROR);
        Page<DistributedJudgeNode> nodePage = distributedJudgeNodeService.page(new Page<>(current, size),
                distributedJudgeNodeService.getQueryWrapper(nodeQueryRequest));
        return ResultUtils.success(distributedJudgeNodeService.getNodeVOPage(nodePage, request));
    }

    /**
     * 获取在线节点列表
     *
     * @param request 请求
     * @return 在线节点列表
     */
    @GetMapping("/online")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取在线节点列表")
    public BaseResponse<List<JudgeNodeVO>> getOnlineNodes(HttpServletRequest request) {
        List<DistributedJudgeNode> onlineNodes = distributedJudgeNodeService.getOnlineNodes();
        List<JudgeNodeVO> nodeVOList = onlineNodes.stream()
                .map(node -> distributedJudgeNodeService.getNodeVO(node, request))
                .collect(java.util.stream.Collectors.toList());
        return ResultUtils.success(nodeVOList);
    }

    /**
     * 节点心跳上报（包含监控数据）
     *
     * @param nodeId      节点ID
     * @param cpuUsage    CPU使用率
     * @param memoryUsage 内存使用率
     * @param diskUsage   磁盘使用率
     * @param activeTasks 活跃任务数
     * @return 是否成功
     */
    @PostMapping("/heartbeat")
    @Operation(summary = "节点心跳上报")
    public BaseResponse<Boolean> heartbeat(@RequestParam String nodeId,
                                           @RequestParam(required = false) Double cpuUsage,
                                           @RequestParam(required = false) Double memoryUsage,
                                           @RequestParam(required = false) Double diskUsage,
                                           @RequestParam(required = false) Integer activeTasks,
                                           HttpServletRequest request) {
        if (!isAuthorizedHeartbeatRequest(request)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权上报节点心跳");
        }
        if (nodeId == null || nodeId.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 记录心跳和监控数据
        boolean result = distributedJudgeNodeService.heartbeatWithMonitorData(nodeId, cpuUsage, memoryUsage, diskUsage, activeTasks);
        return ResultUtils.success(result);
    }

    private boolean isAuthorizedHeartbeatRequest(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        // 1. 内部沙箱节点携带有效 X-Sandbox-Auth 密钥
        String authHeader = request.getHeader(sandboxAuthHeader);
        if (StringUtils.isNotBlank(sandboxAuthSecret) && StringUtils.isNotBlank(authHeader)) {
            if (MessageDigest.isEqual(
                    sandboxAuthSecret.getBytes(StandardCharsets.UTF_8),
                    authHeader.getBytes(StandardCharsets.UTF_8))) {
                return true;
            }
        }
        // 2. 或者已认证的 admin / super_admin 会话
        User loginUser = userService.getLoginUserPermitNull(request);
        if (loginUser != null) {
            UserRoleEnum role = UserRoleEnum.getEnumByValue(loginUser.getUserRole());
            return role != null && role.isHigherOrEqualThan(UserRoleEnum.ADMIN);
        }
        return false;
    }

    /**
     * 启用/禁用节点
     *
     * @param nodeId  节点ID
     * @param enabled 是否启用
     * @param request 请求
     * @return 是否成功
     */
    @PostMapping("/toggle")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "启用/禁用节点")
    public BaseResponse<Boolean> toggleNode(@RequestParam String nodeId, @RequestParam Boolean enabled, HttpServletRequest request) {
        if (nodeId == null || nodeId.trim().isEmpty() || enabled == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        boolean result = distributedJudgeNodeService.toggleNode(nodeId, enabled);
        return ResultUtils.success(result);
    }

    /**
     * 强制下线节点
     *
     * @param nodeId  节点ID
     * @param reason  下线原因
     * @param request 请求
     * @return 是否成功
     */
    @PostMapping("/offline")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "强制下线节点")
    public BaseResponse<Boolean> offlineNode(@RequestParam String nodeId, @RequestParam(required = false) String reason, HttpServletRequest request) {
        if (nodeId == null || nodeId.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        boolean result = distributedJudgeNodeService.offlineNode(nodeId, reason);
        return ResultUtils.success(result);
    }

    /**
     * 手动恢复异常节点
     *
     * @param nodeId  节点ID
     * @param request 请求
     * @return 是否成功
     */
    @PostMapping("/recover")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "手动恢复异常节点")
    public BaseResponse<Boolean> recoverErrorNode(@RequestParam String nodeId, HttpServletRequest request) {
        if (nodeId == null || nodeId.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        log.info("管理员手动恢复异常节点: {}", nodeId);
        boolean result = judgeNodeRegistry != null && judgeNodeRegistry.recoverErrorNode(nodeId);

        if (result) {
            log.info("节点 {} 恢复成功", nodeId);
        } else {
            log.warn("节点 {} 恢复失败", nodeId);
        }

        return ResultUtils.success(result);
    }

    /**
     * 获取所有异常节点列表
     *
     * @param request 请求
     * @return 异常节点列表
     */
    @GetMapping("/error")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "获取异常节点列表")
    public BaseResponse<List<JudgeNodeVO>> getErrorNodes(HttpServletRequest request) {
        List<DistributedJudgeNode> errorNodes = distributedJudgeNodeService.lambdaQuery()
                .eq(DistributedJudgeNode::getStatus, NodeStatusEnum.ERROR.getValue())
                .list();

        List<JudgeNodeVO> nodeVOList = errorNodes.stream()
                .map(node -> distributedJudgeNodeService.getNodeVO(node, request))
                .collect(java.util.stream.Collectors.toList());

        return ResultUtils.success(nodeVOList);
    }

    /**
     * 批量恢复异常节点
     *
     * @param nodeIds 节点ID列表
     * @param request 请求
     * @return 恢复结果统计
     */
    @PostMapping("/recover/batch")
    @AuthCheck(mustRole = UserConstant.SUPER_ADMIN_ROLE)
    @Operation(summary = "批量恢复异常节点")
    public BaseResponse<String> batchRecoverErrorNodes(@RequestBody List<String> nodeIds, HttpServletRequest request) {
        if (nodeIds == null || nodeIds.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        int successCount = 0;
        int failCount = 0;

        for (String nodeId : nodeIds) {
            if (nodeId != null && !nodeId.trim().isEmpty()) {
                boolean result = judgeNodeRegistry != null && judgeNodeRegistry.recoverErrorNode(nodeId);
                if (result) {
                    successCount++;
                    log.info("批量恢复：节点 {} 恢复成功", nodeId);
                } else {
                    failCount++;
                    log.warn("批量恢复：节点 {} 恢复失败", nodeId);
                }
            }
        }

        String resultMsg = String.format("批量恢复完成：成功 %d 个，失败 %d 个", successCount, failCount);
        log.info(resultMsg);

        return ResultUtils.success(resultMsg);
    }
}
