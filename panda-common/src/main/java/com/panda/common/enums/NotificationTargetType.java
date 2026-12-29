package com.panda.common.enums;

import cn.hutool.core.util.StrUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 通知目标类型枚举
 * <p>
 * ALL：全员通知，target_ids 为空
 * ROLE：按角色投递，target_ids 存 roleId 列表（JSON 数组）
 * USER：按用户投递，target_ids 存 userId 列表（JSON 数组）
 * RULES：按发布范围规则段投递（包含/排除叠加），明细存 target_rules 与受众明细表
 *
 * @author panda
 */
@Getter
@AllArgsConstructor
public enum NotificationTargetType {

    ALL("ALL", "全员"),
    ROLE("ROLE", "按角色"),
    USER("USER", "按用户"),
    RULES("RULES", "规则");

    private final String code;
    private final String name;

    public static NotificationTargetType of(String code) {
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
