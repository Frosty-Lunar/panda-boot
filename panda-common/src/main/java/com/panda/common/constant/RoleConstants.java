package com.panda.common.constant;

import cn.hutool.core.util.StrUtil;

/** 后台角色领域常量；字典只负责角色类型的展示。 */
public final class RoleConstants {
    public static final String SUPER_ADMIN_CODE = "SUPER_ADMIN";
    public static final String USER_ROLE_CODE = "USER";
    public static final Integer TYPE_SYSTEM = 1;
    public static final Integer TYPE_CUSTOM = 2;

    private RoleConstants() {
    }

    public static boolean isSuperAdmin(String code) {
        return StrUtil.equals(code, SUPER_ADMIN_CODE);
    }

    public static boolean isSystemRole(Integer type) {
        return TYPE_SYSTEM.equals(type);
    }
}
