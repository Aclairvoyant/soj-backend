package com.sjdddd.sojbackend.distributed.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.distributed.model.dto.NodeQueryRequest;
import com.sjdddd.sojbackend.distributed.model.dto.NodeRegisterRequest;
import com.sjdddd.sojbackend.distributed.model.dto.NodeUpdateRequest;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.model.enums.NodeStatusEnum;
import com.sjdddd.sojbackend.distributed.model.vo.JudgeNodeVO;
import com.sjdddd.sojbackend.distributed.service.DistributedJudgeNodeService;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.mapper.DistributedJudgeNodeMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 分布式判题节点服务实现
 */
@Service
@Slf4j
public class DistributedJudgeNodeServiceImpl extends ServiceImpl<DistributedJudgeNodeMapper, DistributedJudgeNode>
        implements DistributedJudgeNodeService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private ObjectMapper objectMapper;

    private static final String NODE_STATUS_KEY_PREFIX = "distributed:node:status:";
    private static final String NODE_HEARTBEAT_KEY_PREFIX = "distributed:node:heartbeat:";

    @Override
    public void validNode(DistributedJudgeNode distributedJudgeNode, boolean add) {
        if (distributedJudgeNode == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        String nodeId = distributedJudgeNode.getNodeId();
        String nodeName = distributedJudgeNode.getNodeName();
        String ipAddress = distributedJudgeNode.getIpAddress();
        Integer port = distributedJudgeNode.getPort();

        // 创建时，参数不能为空
        if (add) {
            ThrowUtils.throwIf(StringUtils.isAnyBlank(nodeId, nodeName, ipAddress), ErrorCode.PARAMS_ERROR);
            ThrowUtils.throwIf(ObjectUtils.isEmpty(port), ErrorCode.PARAMS_ERROR);
        }
        // 有参数则校验
        if (StringUtils.isNotBlank(nodeId) && nodeId.length() > 64) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "节点ID过长");
        }
        if (StringUtils.isNotBlank(nodeName) && nodeName.length() > 128) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "节点名称过长");
        }
        if (port != null && (port < 1 || port > 65535)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "端口号不合法");
        }
    }

    @Override
    public QueryWrapper<DistributedJudgeNode> getQueryWrapper(NodeQueryRequest nodeQueryRequest) {
        QueryWrapper<DistributedJudgeNode> queryWrapper = new QueryWrapper<>();
        if (nodeQueryRequest == null) {
            return queryWrapper;
        }
        String nodeId = nodeQueryRequest.getNodeId();
        String nodeName = nodeQueryRequest.getNodeName();
        String ipAddress = nodeQueryRequest.getIpAddress();
        Integer status = nodeQueryRequest.getStatus();
        String language = nodeQueryRequest.getLanguage();
        String tag = nodeQueryRequest.getTag();

        // 拼接查询条件
        queryWrapper.like(StringUtils.isNotBlank(nodeId), "nodeId", nodeId);
        queryWrapper.like(StringUtils.isNotBlank(nodeName), "nodeName", nodeName);
        queryWrapper.like(StringUtils.isNotBlank(ipAddress), "ipAddress", ipAddress);
        queryWrapper.eq(ObjectUtils.isNotEmpty(status), "status", status);
        if (StringUtils.isNotBlank(language)) queryWrapper.apply("JSON_CONTAINS(supportedLanguages, JSON_QUOTE({0}))", normalizeLanguage(language));
        queryWrapper.like(StringUtils.isNotBlank(tag), "tags", tag);
        queryWrapper.eq("isDelete", false);
        queryWrapper.orderByDesc("createTime");
        return queryWrapper;
    }

    @Override
    public JudgeNodeVO getNodeVO(DistributedJudgeNode distributedJudgeNode, HttpServletRequest request) {
        JudgeNodeVO nodeVO = new JudgeNodeVO();
        BeanUtils.copyProperties(distributedJudgeNode, nodeVO);

        // 设置状态文本
        NodeStatusEnum statusEnum = NodeStatusEnum.getEnumByValue(distributedJudgeNode.getStatus());
        if (statusEnum != null) {
            nodeVO.setStatusText(statusEnum.getText());
        }

        // 解析支持的编程语言
        String supportedLanguagesStr = distributedJudgeNode.getSupportedLanguages();
        if (StringUtils.isNotBlank(supportedLanguagesStr)) {
            try {
                List<String> supportedLanguages = objectMapper.readValue(supportedLanguagesStr, new TypeReference<List<String>>() {});
                nodeVO.setSupportedLanguages(supportedLanguages);
            } catch (Exception e) {
                log.error("解析支持的编程语言失败", e);
            }
        }

        // 解析节点标签
        String tagsStr = distributedJudgeNode.getTags();
        if (StringUtils.isNotBlank(tagsStr)) {
            try {
                List<String> tags;
                if (objectMapper.readTree(tagsStr).isObject()) {
                    java.util.Map<String, Object> legacy = objectMapper.readValue(tagsStr, new TypeReference<java.util.Map<String, Object>>() {});
                    tags = legacy.values().stream().map(String::valueOf).toList();
                } else {
                    tags = objectMapper.readValue(tagsStr, new TypeReference<List<String>>() {});
                }
                nodeVO.setTags(tags);
            } catch (Exception e) {
                log.error("解析节点标签失败", e);
            }
        }

        // 获取活跃任务数（从Redis获取）
        String nodeId = distributedJudgeNode.getNodeId();
        try {
            // 使用新的String键格式，避免与状态键冲突
            Object activeTaskCount = stringRedisTemplate.opsForHash().get("distributed:node:monitor:" + nodeId, "activeTasks");
            if (activeTaskCount != null) {
                nodeVO.setActiveTaskCount(Integer.parseInt(activeTaskCount.toString()));
            } else {
                nodeVO.setActiveTaskCount(0);
            }
        } catch (Exception e) {
            log.error("获取节点活跃任务数失败", e);
            nodeVO.setActiveTaskCount(0);
        }

        return nodeVO;
    }

    @Override
    public Page<JudgeNodeVO> getNodeVOPage(Page<DistributedJudgeNode> distributedJudgeNodePage, HttpServletRequest request) {
        List<DistributedJudgeNode> nodeList = distributedJudgeNodePage.getRecords();
        Page<JudgeNodeVO> nodeVOPage = new Page<>(distributedJudgeNodePage.getCurrent(), distributedJudgeNodePage.getSize(), distributedJudgeNodePage.getTotal());
        if (nodeList.isEmpty()) {
            return nodeVOPage;
        }
        // 填充信息
        List<JudgeNodeVO> nodeVOList = nodeList.stream()
                .map(node -> getNodeVO(node, request))
                .collect(Collectors.toList());
        nodeVOPage.setRecords(nodeVOList);
        return nodeVOPage;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public long registerNode(NodeRegisterRequest nodeRegisterRequest) {
        // 校验参数
        if (nodeRegisterRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        DistributedJudgeNode distributedJudgeNode = new DistributedJudgeNode();
        BeanUtils.copyProperties(nodeRegisterRequest, distributedJudgeNode);
        validNode(distributedJudgeNode, true);

        int restored = this.baseMapper.restoreDeleted(nodeRegisterRequest.getNodeId());
        // 检查节点是否已存在
        QueryWrapper<DistributedJudgeNode> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("nodeId", nodeRegisterRequest.getNodeId());
        DistributedJudgeNode existNode = this.getOne(queryWrapper);
        if (existNode != null) {
            // 如果节点已存在，更新节点信息；软删除复活的节点直接恢复为在线状态
            existNode.setNodeName(nodeRegisterRequest.getNodeName());
            existNode.setIpAddress(nodeRegisterRequest.getIpAddress());
            existNode.setPort(nodeRegisterRequest.getPort());
            if (nodeRegisterRequest.getWeight() != null) {
                existNode.setWeight(nodeRegisterRequest.getWeight());
            }
            if (nodeRegisterRequest.getMaxConcurrentTasks() != null) {
                existNode.setMaxConcurrentTasks(nodeRegisterRequest.getMaxConcurrentTasks());
            }
            existNode.setDescription(nodeRegisterRequest.getDescription());
            if (restored > 0 || (!NodeStatusEnum.DISABLED.getValue().equals(existNode.getStatus())
                    && !NodeStatusEnum.ERROR.getValue().equals(existNode.getStatus()))) {
                existNode.setStatus(NodeStatusEnum.ONLINE.getValue());
            }
            existNode.setLastHeartBeat(new Date());

            // 处理支持的编程语言
            if (nodeRegisterRequest.getSupportedLanguages() != null) {
                existNode.setSupportedLanguages(objectMapper.writeValueAsString(nodeRegisterRequest.getSupportedLanguages()));
            }
            // 处理节点标签
            if (nodeRegisterRequest.getTags() != null) {
                existNode.setTags(objectMapper.writeValueAsString(nodeRegisterRequest.getTags()));
            }

            boolean result = this.updateById(existNode);
            if (!result) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR);
            }
            heartbeat(existNode.getNodeId());
            return existNode.getId();
        }

        // 设置默认值
        distributedJudgeNode.setStatus(NodeStatusEnum.ONLINE.getValue());
        if(distributedJudgeNode.getWeight()==null) distributedJudgeNode.setWeight(100);
        if(distributedJudgeNode.getMaxConcurrentTasks()==null) distributedJudgeNode.setMaxConcurrentTasks(50);
        distributedJudgeNode.setRegisterTime(new Date());
        distributedJudgeNode.setLastHeartBeat(new Date());

        // 处理支持的编程语言
        if (nodeRegisterRequest.getSupportedLanguages() != null) {
            distributedJudgeNode.setSupportedLanguages(objectMapper.writeValueAsString(nodeRegisterRequest.getSupportedLanguages()));
        }
        // 处理节点标签
        if (nodeRegisterRequest.getTags() != null) {
            distributedJudgeNode.setTags(objectMapper.writeValueAsString(nodeRegisterRequest.getTags()));
        }

        boolean result = this.save(distributedJudgeNode);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        heartbeat(distributedJudgeNode.getNodeId());
        return distributedJudgeNode.getId();
    }

    @Override
    public boolean updateNode(NodeUpdateRequest nodeUpdateRequest) {
        if (nodeUpdateRequest == null || nodeUpdateRequest.getId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        DistributedJudgeNode distributedJudgeNode = new DistributedJudgeNode();
        BeanUtils.copyProperties(nodeUpdateRequest, distributedJudgeNode);
        // 参数校验
        validNode(distributedJudgeNode, false);
        long id = nodeUpdateRequest.getId();
        // 判断是否存在
        DistributedJudgeNode oldNode = this.getById(id);
        ThrowUtils.throwIf(oldNode == null, ErrorCode.NOT_FOUND_ERROR);

        // 处理支持的编程语言
        if (nodeUpdateRequest.getSupportedLanguages() != null) {
            distributedJudgeNode.setSupportedLanguages(objectMapper.writeValueAsString(nodeUpdateRequest.getSupportedLanguages()));
        }
        // 处理节点标签
        if (nodeUpdateRequest.getTags() != null) {
            distributedJudgeNode.setTags(objectMapper.writeValueAsString(nodeUpdateRequest.getTags()));
        }

        boolean result = this.updateById(distributedJudgeNode);
        return result;
    }

    @Override
    public boolean heartbeat(String nodeId) {
        if (StringUtils.isBlank(nodeId)) {
            return false;
        }

        QueryWrapper<DistributedJudgeNode> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("nodeId", nodeId);
        DistributedJudgeNode node = this.getOne(queryWrapper);
        if (node == null) {
            return false;
        }

        // Administrative and error states require explicit recovery.
        if (NodeStatusEnum.DISABLED.getValue().equals(node.getStatus()) || NodeStatusEnum.ERROR.getValue().equals(node.getStatus())) return true;
        node.setLastHeartBeat(new Date());
        node.setStatus(NodeStatusEnum.ONLINE.getValue());

        boolean result = this.updateById(node);

        // 更新Redis缓存 - 使用String操作与JudgeNodeRegistry保持一致
        if (result) {
            try {
                // 使用String操作存储心跳时间，与JudgeNodeRegistry保持一致
                stringRedisTemplate.opsForValue().set(NODE_HEARTBEAT_KEY_PREFIX + nodeId,
                    String.valueOf(System.currentTimeMillis()),
                    Duration.ofSeconds(60));

                // 使用String操作存储状态，与JudgeNodeRegistry保持一致
                stringRedisTemplate.opsForValue().set(NODE_STATUS_KEY_PREFIX + nodeId,
                    "online",
                    Duration.ofSeconds(60));
            } catch (Exception e) {
                log.error("更新节点心跳缓存失败", e);
            }
        }

        return result;
    }

    @Override
    public boolean heartbeatWithMonitorData(String nodeId, Double cpuUsage, Double memoryUsage, Double diskUsage, Integer activeTasks) {
        if (StringUtils.isBlank(nodeId)) {
            return false;
        }

        // 首先执行基本的心跳更新
        boolean heartbeatResult = heartbeat(nodeId);
        if (!heartbeatResult) {
            return false;
        }

        // 保存监控数据到Redis（实时数据）
        try {
            String monitorKey = "distributed:node:monitor:" + nodeId;
            if (cpuUsage != null) {
                stringRedisTemplate.opsForHash().put(monitorKey, "cpuUsage", cpuUsage.toString());
            }
            if (memoryUsage != null) {
                stringRedisTemplate.opsForHash().put(monitorKey, "memoryUsage", memoryUsage.toString());
            }
            if (diskUsage != null) {
                stringRedisTemplate.opsForHash().put(monitorKey, "diskUsage", diskUsage.toString());
            }
            if (activeTasks != null) {
                stringRedisTemplate.opsForHash().put(monitorKey, "activeTasks", activeTasks.toString());
                // 同时更新节点状态中的活跃任务数 - 使用单独的String键，避免与状态键冲突
                stringRedisTemplate.opsForValue().set(NODE_STATUS_KEY_PREFIX + nodeId + ":activeConnections",
                    activeTasks.toString(),
                    Duration.ofMinutes(5));
            }
            stringRedisTemplate.opsForHash().put(monitorKey, "lastUpdate", String.valueOf(System.currentTimeMillis()));

            // 设置监控数据过期时间为5分钟
            stringRedisTemplate.expire(monitorKey, Duration.ofMinutes(5));

            log.debug("节点 {} 监控数据已更新: CPU={}, Memory={}, Disk={}, ActiveTasks={}",
                     nodeId, cpuUsage, memoryUsage, diskUsage, activeTasks);

        } catch (Exception e) {
            log.error("保存节点监控数据失败: nodeId={}", nodeId, e);
            // 不影响心跳结果，仅记录错误
        }

        return true;
    }

    @Override
    public List<DistributedJudgeNode> getOnlineNodes() {
        QueryWrapper<DistributedJudgeNode> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("status", NodeStatusEnum.ONLINE.getValue());
        queryWrapper.eq("isDelete", false);
        return this.list(queryWrapper);
    }

    @Override
    public List<DistributedJudgeNode> getOnlineNodesByLanguage(String language) {
        if (StringUtils.isBlank(language)) {
            return getOnlineNodes();
        }

        QueryWrapper<DistributedJudgeNode> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("status", NodeStatusEnum.ONLINE.getValue());
        queryWrapper.apply("JSON_CONTAINS(supportedLanguages, JSON_QUOTE({0}))", normalizeLanguage(language));
        queryWrapper.eq("isDelete", false);
        return this.list(queryWrapper);
    }

    @Override
    public boolean toggleNode(String nodeId, boolean enabled) {
        if (StringUtils.isBlank(nodeId)) {
            return false;
        }

        QueryWrapper<DistributedJudgeNode> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("nodeId", nodeId);
        DistributedJudgeNode node = this.getOne(queryWrapper);
        if (node == null) {
            return false;
        }

        // 设置节点状态
        node.setStatus(enabled ? NodeStatusEnum.ONLINE.getValue() : NodeStatusEnum.DISABLED.getValue());

        boolean result = this.updateById(node);

        // 更新Redis缓存 - 使用String操作与JudgeNodeRegistry保持一致
        if (result) {
            try {
                String status = enabled ? "online" : "offline";
                stringRedisTemplate.opsForValue().set(NODE_STATUS_KEY_PREFIX + nodeId,
                    status,
                    Duration.ofSeconds(60));
            } catch (Exception e) {
                log.error("更新节点状态缓存失败", e);
            }
        }

        return result;
    }

    public static String normalizeLanguage(String language) {
        String trimmed = language.trim().toLowerCase(java.util.Locale.ROOT);
        return switch (trimmed) {
            case "python3" -> "python";
            case "c++" -> "cpp";
            case "golang" -> "go";
            default -> trimmed;
        };
    }

    @Override
    public boolean deleteNode(Long id) {
        DistributedJudgeNode node = this.getById(id);
        if (node == null) {
            return false;
        }
        if (!this.removeById(id)) {
            return false;
        }
        String nodeId = node.getNodeId();
        stringRedisTemplate.delete(List.of(
                NODE_STATUS_KEY_PREFIX + nodeId,
                NODE_HEARTBEAT_KEY_PREFIX + nodeId,
                NODE_HEARTBEAT_KEY_PREFIX + nodeId + ":failures",
                "distributed:node:monitor:" + nodeId,
                "distributed:node:activeConnections:" + nodeId,
                NODE_STATUS_KEY_PREFIX + nodeId + ":activeConnections"
        ));
        return true;
    }
    @Override
    public boolean offlineNode(String nodeId, String reason) {
        if (StringUtils.isBlank(nodeId)) {
            return false;
        }

        QueryWrapper<DistributedJudgeNode> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("nodeId", nodeId);
        DistributedJudgeNode node = this.getOne(queryWrapper);
        if (node == null) {
            return false;
        }

        // 设置节点为异常状态
        node.setStatus(NodeStatusEnum.ERROR.getValue());
        if (StringUtils.isNotBlank(reason)) {
            node.setDescription(StringUtils.defaultString(node.getDescription()) + " [强制下线原因: " + reason + "]");
        }

        boolean result = this.updateById(node);

        // 更新Redis缓存 - 使用String操作与JudgeNodeRegistry保持一致
        if (result) {
            try {
                stringRedisTemplate.opsForValue().set(NODE_STATUS_KEY_PREFIX + nodeId,
                    "error",
                    Duration.ofSeconds(60));
            } catch (Exception e) {
                log.error("更新节点状态缓存失败", e);
            }
        }

        return result;
    }

}
