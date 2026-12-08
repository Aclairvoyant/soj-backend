package com.sjdddd.sojbackend.distributed.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 分布式判题节点实体
 */
@TableName(value = "distributed_judge_node")
@Data
public class DistributedJudgeNode implements Serializable {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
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
     * 负载均衡权重
     */
    private Integer weight;

    /**
     * 最大并发任务数
     */
    private Integer maxConcurrentTasks;

    /**
     * 支持的编程语言（JSON格式）
     */
    private String supportedLanguages;

    /**
     * 节点标签（JSON格式）
     */
    private String tags;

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
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    /**
     * 是否删除（0-未删除，1-已删除）
     */
    @TableLogic
    private Integer isDelete;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}
