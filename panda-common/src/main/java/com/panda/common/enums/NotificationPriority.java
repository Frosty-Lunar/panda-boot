package com.panda.common.enums;

import cn.hutool.core.util.StrUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 通知优先级枚举
 *
 * @author panda
 */
@Getter
@AllArgsConstructor
public enum NotificationPriority {

    NORMAL("NORMAL", "普通"),
    IMPORTANT("IMPORTANT", "重要"),
    URGENT("URGENT", "紧急");

    private final String code;
    private final String name;

    public static NotificationPriority of(String code) {
        if (StrUtil.isBlank(code)) {
            return null;
        }
        return Arrays.stream(values())
                .filter(item -> item.code.equalsIgnoreCase(code))
                .findFirst()
                .orElse(null);
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }
}
