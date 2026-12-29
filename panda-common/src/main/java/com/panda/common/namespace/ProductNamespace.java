package com.panda.common.namespace;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 产品级 Redis 命名空间。
 *
 * <p>业务缓存（CACHE）、短生命周期状态（STATE）、认证撤销（AUTH）与会话（session）等域的
 * key 前缀全部由此派生，不再各域单独配置或各自硬编码产品名。启动时由 {@code system_config}
 * 表的 {@code product.namespace} 项装载；未配置、读取失败或取值非法时回退 {@link #DEFAULT}。</p>
 */
public final class ProductNamespace {

    public static final String DEFAULT = "PANDA";

    private static final Pattern PATTERN = Pattern.compile("[A-Z0-9_]{1,32}");

    private static volatile String current = DEFAULT;

    private ProductNamespace() {
    }

    public static String current() {
        return current;
    }

    /**
     * 仅允许启动引导（system_config 装载器）调用；非法值回退默认命名空间。
     */
    public static void applyConfigured(String candidate) {
        current = normalize(candidate);
    }

    /**
     * 归一化命名空间：去除首尾空白并转大写；不符合 {@code [A-Z0-9_]{1,32}} 时回退默认值。
     */
    public static String normalize(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return DEFAULT;
        }
        String normalized = candidate.trim().toUpperCase(Locale.ROOT);
        return PATTERN.matcher(normalized).matches() ? normalized : DEFAULT;
    }
}
