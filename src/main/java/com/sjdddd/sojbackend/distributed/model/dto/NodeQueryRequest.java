package com.sjdddd.sojbackend.distributed.model.dto;

import com.sjdddd.sojbackend.common.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 节点查询请求
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class NodeQueryRequest extends PageRequest implements Serializable {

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
     * 状态：0-离线，1-在线，2-异常
     */
    private Integer status;

    /**
     * 支持的编程语言
     */
    private String language;

    /**
     * 节点标签
     */
    private String tag;

    private static final long serialVersionUID = 1L;
}