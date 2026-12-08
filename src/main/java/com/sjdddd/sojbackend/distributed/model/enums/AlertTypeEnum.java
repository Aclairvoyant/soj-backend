package com.sjdddd.sojbackend.distributed.model.enums;

import org.apache.commons.lang3.ObjectUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 告警类型枚举
 */
public enum AlertTypeEnum {

    CPU_HIGH("CPU_HIGH", "CPU使用率过高"),
    MEMORY_HIGH("MEMORY_HIGH", "内存使用率过高"),
    DISK_HIGH("DISK_HIGH", "磁盘使用率过高"),
    QUEUE_FULL("QUEUE_FULL", "任务队列拥堵"),
    NODE_OFFLINE("NODE_OFFLINE", "节点离线"),
    NODE_ERROR("NODE_ERROR", "节点异常"),
    HEARTBEAT_TIMEOUT("HEARTBEAT_TIMEOUT", "节点心跳超时"),
    SUCCESS_RATE_LOW("SUCCESS_RATE_LOW", "成功率过低"),
    RESPONSE_TIME_HIGH("RESPONSE_TIME_HIGH", "响应时间过长"),
    SYSTEM_ERROR("SYSTEM_ERROR", "系统异常");

    private final String value;

    private final String text;

    AlertTypeEnum(String value, String text) {
        this.value = value;
        this.text = text;
    }

    /**
     * 获取值列表
     *
     * @return 值列表
     */
    public static List<String> getValues() {
        return Arrays.stream(values()).map(item -> item.value).collect(Collectors.toList());
    }

    /**
     * 根据 value 获取枚举
     *
     * @param value 值
     * @return 枚举
     */
    public static AlertTypeEnum getEnumByValue(String value) {
        if (ObjectUtils.isEmpty(value)) {
            return null;
        }
        for (AlertTypeEnum anEnum : AlertTypeEnum.values()) {
            if (anEnum.value.equals(value)) {
                return anEnum;
            }
        }
        return null;
    }

    public String getValue() {
        return value;
    }

    public String getText() {
        return text;
    }
}