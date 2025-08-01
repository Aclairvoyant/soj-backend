package com.sjdddd.sojbackend.model.enums;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.lang3.ObjectUtils;

/**
 * 用户角色枚举
 *
  
 */
public enum UserRoleEnum {

    BAN("被封号", "ban", 1),
    USER("用户", "user", 2),
    ADMIN("管理员", "admin", 3),
    SUPER_ADMIN("超级管理员", "super_admin", 4);

    private final String text;

    private final String value;

    private final Integer level;

    UserRoleEnum(String text, String value, Integer level) {
        this.text = text;
        this.value = value;
        this.level = level;
    }

    /**
     * 获取值列表
     *
     * @return
     */
    public static List<String> getValues() {
        return Arrays.stream(values()).map(item -> item.value).collect(Collectors.toList());
    }

    /**
     * 根据 value 获取枚举
     *
     * @param value
     * @return
     */
    public static UserRoleEnum getEnumByValue(String value) {
        if (ObjectUtils.isEmpty(value)) {
            return null;
        }
        for (UserRoleEnum anEnum : UserRoleEnum.values()) {
            if (anEnum.value.equals(value)) {
                return anEnum;
            }
        }
        return null;
    }

    /**
     * 根据 text 获取枚举
     *
     * @param text
     * @return
     */
    public static UserRoleEnum getEnumByText(String text) {
        if (ObjectUtils.isEmpty(text)) {
            return null;
        }
        for (UserRoleEnum anEnum : UserRoleEnum.values()) {
            if (anEnum.text.equals(text) || anEnum.value.equalsIgnoreCase(text)) {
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

    public Integer getLevel() {
        return level;
    }

    /**
     * 判断当前角色是否大于等于目标角色级别
     *
     * @param targetRole 目标角色
     * @return true表示当前角色级别大于等于目标角色
     */
    public boolean isHigherOrEqualThan(UserRoleEnum targetRole) {
        if (targetRole == null) {
            return false;
        }
        return this.level >= targetRole.level;
    }

    /**
     * 判断当前角色是否大于目标角色级别
     *
     * @param targetRole 目标角色
     * @return true表示当前角色级别大于目标角色
     */
    public boolean isHigherThan(UserRoleEnum targetRole) {
        if (targetRole == null) {
            return false;
        }
        return this.level > targetRole.level;
    }

    /**
     * 根据value判断是否有权限
     *
     * @param userRole 用户角色值
     * @param requiredRole 需要的角色
     * @return 是否有权限
     */
    public static boolean hasPermission(String userRole, UserRoleEnum requiredRole) {
        UserRoleEnum currentRole = getEnumByValue(userRole);
        if (currentRole == null || requiredRole == null) {
            return false;
        }
        return currentRole.isHigherOrEqualThan(requiredRole);
    }
}
