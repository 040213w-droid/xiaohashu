package com.quanxiaoha.xiaohashu.user.biz.enums;

import java.util.Arrays;

/**
 * 用户性别枚举。
 */
public enum SexEnum {
    UNKNOWN(0), // 未知
    MALE(1), // 男
    FEMALE(2); // 女

    private final int value;

    SexEnum(int value) {
        this.value = value;
    }

    /**
     * 校验性别值是否在允许范围内。
     *
     * @param value 性别值
     * @return 是否有效
     */
    public static boolean isValid(Integer value) {
        return value != null && Arrays.stream(values()).anyMatch(item -> item.value == value);
    }
}
