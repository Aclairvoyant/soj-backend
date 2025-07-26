package com.sjdddd.sojbackend.model.enums;

import org.apache.commons.lang3.ObjectUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 比赛类型枚举
 */
public enum ContestTypeEnum {

    ACM(1, "ACM", "ACM赛制"),
    OI(2, "OI", "OI赛制"),
    IOI(3, "IOI", "IOI赛制");

    private final int code;
    private final String text;
    private final String name;

    ContestTypeEnum(int code, String text, String name) {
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
    public static ContestTypeEnum getByCode(Integer code) {
        if (ObjectUtils.isEmpty(code)) {
            return null;
        }
        for (ContestTypeEnum anEnum : ContestTypeEnum.values()) {
            if (anEnum.code == code) {
                return anEnum;
            }
        }
        return null;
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