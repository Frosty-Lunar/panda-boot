package com.panda.common.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 缓存分类枚举
 * <p>用于动态统计各业务类别的缓存数量</p>
 *
 * @author Panda
 * @since 2025-05-21
 */
@Getter
@RequiredArgsConstructor
public enum CacheCategory {

    USER("user", "page.monitor.cache.userCache"),
    ROLE("role", "page.monitor.cache.roleCache"),
    MENU("menu", "page.monitor.cache.menuCache"),
    DICT("dict", "page.monitor.cache.dictCache"),
    PERMISSION("permission", "page.monitor.cache.permissionCache"),
    QUERY("query", "page.monitor.cache.queryCache");

    /**
     * 缓存分类标识（用于构建 Redis pattern）
     */
    private final String key;

    /**
     * 国际化标签 Key（前端用于多语言显示）
     */
    private final String labelKey;
}
