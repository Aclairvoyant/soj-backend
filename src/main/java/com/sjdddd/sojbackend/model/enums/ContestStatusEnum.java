package com.sjdddd.sojbackend.model.enums;

import org.apache.commons.lang3.ObjectUtils;

import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 比赛状态枚举
 */
public enum ContestStatusEnum {

    WAITING(0, "WAITING", "等待开始"),
    RUNNING(1, "RUNNING", "进行中"),
    ENDED(2, "ENDED", "已结束");

    private final int code;
    private final String text;
    private final String name;

    ContestStatusEnum(int code, String text, String name) {
        this.code = code;
        this.text = text;
        this.name = name;
    }

    /**
     * 获取值列表
     *
     * @return
     */
    public static List<Integer> getValues() {
        return Arrays.stream(values()).map(item -> item.code).collect(Collectors.toList());
    }

    /**
     * 根据 code 获取枚举
     *
     * @param code
     * @return
     */
    public static ContestStatusEnum getByCode(Integer code) {
        if (ObjectUtils.isEmpty(code)) {
            return null;
        }
        for (ContestStatusEnum anEnum : ContestStatusEnum.values()) {
            if (anEnum.code == code) {
                return anEnum;
            }
        }
        return null;
    }

    /**
     * 根据时间获取比赛状态
     *
     * @param startTime 开始时间
     * @param endTime   结束时间
     * @return
     */
    public static ContestStatusEnum getStatusByTime(Date startTime, Date endTime) {
        if (startTime == null || endTime == null) {
            return WAITING;
        }
        
        Date now = new Date();
        if (now.before(startTime)) {
            return WAITING;
        } else if (now.after(endTime)) {
            return ENDED;
        } else {
            return RUNNING;
        }
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public String getName() {
        return name;
    }

    public String getValue() {
        return text;
    }
}