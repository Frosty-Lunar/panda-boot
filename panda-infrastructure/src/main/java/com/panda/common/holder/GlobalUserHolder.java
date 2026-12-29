package com.panda.common.holder;

import com.panda.security.auth.StpSystem;

/**
 * 后台账号上下文，解析当前 system 端登录 ID。
 *
 * <p>用户资料不再写入 Sa 会话快照，需要用户名、姓名等资料时按登录 ID
 * 走带缓存的用户查询（{@code user:info}），由调用方自行获取。</p>
 *
 * @author Panda
 */
public final class GlobalUserHolder {

    private GlobalUserHolder() {}

    /**
     * 获取当前登录用户ID（自动识别 system 端）
     * 在异步线程等无 Sa-Token 上下文的场景下安全返回 null
     */
    public static Long getLoginId() {
        try {
            if (StpSystem.isLogin()) {
                return StpSystem.getLoginIdAsLong();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /**
     * 获取当前登录用户ID（无登录返回默认值）
     */
    public static Long getLoginIdOrDefault(Long defaultValue) {
        Long id = getLoginId();
        return id != null ? id : defaultValue;
    }

    /**
     * 获取登录用户 ID（与 {@link #getLoginId()} 等价，历史命名保留）
     */
    public static Long getUserId() {
        return getLoginId();
    }
}
