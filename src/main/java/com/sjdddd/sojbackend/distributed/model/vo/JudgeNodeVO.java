package com.sjdddd.sojbackend.distributed.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * 判题节点视图对象
 */
@Data
public class JudgeNodeVO implements Serializable {

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 节点唯一标识
     */
    private String nodeId;

    /**
     * 节点名称
     */
    private String nodeName;

    /**
     * IP地址
     */
    private String ipAddress;

    /**
     * 服务端口
     */
    private Integer port;

    /**
     * 状态：0-离线，1-在线，2-异常
     */
    private Integer status;

    /**
     * 状态文本
     */
    private String statusText;

    /**
     * 负载均衡权重
     */
    private Integer weight;

    /**
     * 最大并发任务数
     */
    private Integer maxConcurrentTasks;

    /**
     * 当前活跃任务数
     */
    private Integer activeTaskCount;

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

    /**
     * 注册时间
     */
    private Date registerTime;

    /**
     * 最后心跳时间
     */
    private Date lastHeartBeat;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    private static final long serialVersionUID = 1L;
}