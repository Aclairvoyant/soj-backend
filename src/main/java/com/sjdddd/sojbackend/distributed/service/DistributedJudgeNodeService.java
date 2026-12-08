package com.sjdddd.sojbackend.distributed.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.IService;
import com.sjdddd.sojbackend.distributed.model.dto.NodeQueryRequest;
import com.sjdddd.sojbackend.distributed.model.dto.NodeRegisterRequest;
import com.sjdddd.sojbackend.distributed.model.dto.NodeUpdateRequest;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.model.vo.JudgeNodeVO;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 分布式判题节点服务
 */
public interface DistributedJudgeNodeService extends IService<DistributedJudgeNode> {

    /**
     * 校验节点信息
     *
     * @param distributedJudgeNode 节点信息
     * @param add                  是否为创建校验
     */
    void validNode(DistributedJudgeNode distributedJudgeNode, boolean add);

    /**
     * 获取查询条件
     *
     * @param nodeQueryRequest 节点查询请求
     * @return QueryWrapper
     */
    QueryWrapper<DistributedJudgeNode> getQueryWrapper(NodeQueryRequest nodeQueryRequest);

    /**
     * 获取节点封装
     *
     * @param distributedJudgeNode 节点信息
     * @param request              请求
     * @return JudgeNodeVO
     */
    JudgeNodeVO getNodeVO(DistributedJudgeNode distributedJudgeNode, HttpServletRequest request);

    /**
     * 分页获取节点封装
     *
     * @param distributedJudgeNodePage 节点分页
     * @param request                  请求
     * @return Page<JudgeNodeVO>
     */
    Page<JudgeNodeVO> getNodeVOPage(Page<DistributedJudgeNode> distributedJudgeNodePage, HttpServletRequest request);

    /**
     * 节点注册
     *
     * @param nodeRegisterRequest 节点注册请求
     * @return 节点ID
     */
    long registerNode(NodeRegisterRequest nodeRegisterRequest);

    /**
     * 更新节点信息
     *
     * @param nodeUpdateRequest 节点更新请求
     * @return 是否成功
     */
    boolean updateNode(NodeUpdateRequest nodeUpdateRequest);

    /**
     * 节点心跳
     *
     * @param nodeId 节点ID
     * @return 是否成功
     */
    boolean heartbeat(String nodeId);

    /**
     * 节点心跳（包含监控数据）
     *
     * @param nodeId      节点ID
     * @param cpuUsage    CPU使用率
     * @param memoryUsage 内存使用率
     * @param diskUsage   磁盘使用率
     * @param activeTasks 活跃任务数
     * @return 是否成功
     */
    boolean heartbeatWithMonitorData(String nodeId, Double cpuUsage, Double memoryUsage, Double diskUsage, Integer activeTasks);

    /**
     * 获取在线节点列表
     *
     * @return 在线节点列表
     */
    List<DistributedJudgeNode> getOnlineNodes();

    /**
     * 获取支持指定语言的在线节点列表
     *
     * @param language 编程语言
     * @return 节点列表
     */
    List<DistributedJudgeNode> getOnlineNodesByLanguage(String language);

    /**
     * 启用/禁用节点
     *
     * @param nodeId  节点ID
     * @param enabled 是否启用
     * @return 是否成功
     */
    boolean toggleNode(String nodeId, boolean enabled);

    /**
     * 强制下线节点
     *
     * @param nodeId 节点ID
     * @param reason 下线原因
     * @return 是否成功
     */
    boolean deleteNode(Long id);

    boolean offlineNode(String nodeId, String reason);
}