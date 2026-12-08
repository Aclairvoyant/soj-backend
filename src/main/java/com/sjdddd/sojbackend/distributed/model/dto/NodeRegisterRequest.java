package com.sjdddd.sojbackend.distributed.model.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 节点注册请求
 */
@Data
public class NodeRegisterRequest implements Serializable {

    /**
     * 节点唯一标识
     */
    @NotBlank(message = "节点ID不能为空")
    private String nodeId;

    /**
     * 节点名称
     */
    @NotBlank(message = "节点名称不能为空")
    private String nodeName;

    /**
     * IP地址
     */
    @NotBlank(message = "IP地址不能为空")
    private String ipAddress;

    /**
     * 服务端口
     */
    @NotNull(message = "服务端口不能为空")
    private Integer port;

    /**
     * 负载均衡权重
     */
    private Integer weight = 1;

    /**
     * 最大并发任务数
     */
    private Integer maxConcurrentTasks = 10;

    /**
     * 支持的编程语言列表
     */
    private List<String> supportedLanguages;

    /**
     * 节点标签列表
     */
    private List<String> tags;

    /**
     * 节点描述
     */
    private String description;

    private static final long serialVersionUID = 1L;
}