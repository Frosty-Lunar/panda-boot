package com.panda.common.constant;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 登录类型枚举
 */
@Getter
@AllArgsConstructor
public enum LoginTypeEnum {
    PASSWORD(1, "用户名密码登录"),
    PHONE(2, "手机号登录"),
    EMAIL(3, "邮箱登录"),
    THIRD_PARTY(4, "第三方登录"),
    PERMISSION_DENIED(5, "权限异常访问");

    /**
     * 类型编码
     */
    private final Integer code;

    /**
     * 类型描述
     */
    private final String description;
}
