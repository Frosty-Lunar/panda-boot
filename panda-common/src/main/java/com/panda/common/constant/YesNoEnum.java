package com.panda.common.constant;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 是否枚举
 */
@Getter
@AllArgsConstructor
public enum YesNoEnum {
    YES(1, "成功"),
    NO(0, "失败");

    /**
     * 类型
     */
    private final Integer code;

    /**
     * 类型名称
     */
    private final String name;
}
