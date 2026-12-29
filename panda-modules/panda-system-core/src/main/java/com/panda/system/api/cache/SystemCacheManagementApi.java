package com.panda.system.api.cache;

import java.util.Collection;
import java.util.Map;

/**
 * 系统缓存监控与失效管理的跨模块契约。
 */
public interface SystemCacheManagementApi {

    Map<String, Object> getLocalCacheStats();

    long evictAll(String cacheName);

    long clearAll();

    long deleteKeys(Collection<String> keys);
}
