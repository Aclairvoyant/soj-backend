package com.sjdddd.sojbackend.distributed.model.dto;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 节点更新请求
 */
@Data
public class NodeUpdateRequest implements Serializable {

    /**
     * 节点ID
     */
    @NotNull(message = "节点ID不能为空")
    private Long id;

    /**
     * 节点名称
     */
    private String nodeName;

    /**
     * 负载均衡权重
     */
    private Integer weight;

    /**
     * 最大并发任务数
     */
    private Integer maxConcurrentTasks;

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