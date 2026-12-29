package com.panda.common.util;

import cn.dev33.satoken.secure.BCrypt;

/**
 * 密码工具类（基于 BCrypt）
 *
 * @author Panda
 */
public final class PasswordUtils {

    private PasswordUtils() {}

    /**
     * 加密密码
     */
    public static String encode(String rawPassword) {
        return BCrypt.hashpw(rawPassword, BCrypt.gensalt());
    }

    /**
     * 校验密码
     */
    public static boolean matches(String rawPassword, String encodedPassword) {
        return BCrypt.checkpw(rawPassword, encodedPassword);
    }
}
