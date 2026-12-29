package com.panda.system.application.service.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import com.panda.framework.cache.BusinessCacheType;
import com.panda.framework.cache.CacheProperties;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * L1（Caffeine）本地缓存分区管理：按 {@link BusinessCacheType} 惰性创建分区，
 * 负责 JSON 载荷读写、精准/整分区驱逐与分区指标。
 *
 * <p>读取失败（反序列化异常）时移除损坏项并回源，不把静默损坏的数据继续暴露给调用方。</p>
 */
@Slf4j
public class LocalBusinessCache {

    private final CacheProperties cacheProperties;
    private final ObjectMapper objectMapper;
    private final Map<BusinessCacheType<?>, Cache<String, String>> partitions = new ConcurrentHashMap<>();

    private volatile long generation;

    public LocalBusinessCache(CacheProperties cacheProperties, ObjectMapper objectMapper) {
        this.cacheProperties = cacheProperties;
        this.objectMapper = objectMapper;
    }

    /**
     * 分区的实际 L1 存活时间：分区未声明时沿用全局兜底配置。
     *
     * <p>这是缓存层的兜底老化窗口，不是数据新鲜度上限——新鲜度由写路径
     * 的精准失效与跨实例广播保证。</p>
     */
    private long localTtlSecondsFor(BusinessCacheType<?> cacheType) {
        long declared = cacheType.localTtlSeconds();
        return declared > BusinessCacheType.INHERIT_LOCAL_TTL
                ? declared
                : cacheProperties.getLocalTtlSeconds();
    }

    /**
     * 分区是否启用 L1。
     *
     * <p>全局开关负责「能否用本地缓存」；分区声明了专属 TTL 时不再受全局
     * TTL 必须为正的限制，否则单个分区的策略会被全局 0 值整体关停。</p>
     */
    private boolean localEnabledFor(BusinessCacheType<?> cacheType) {
        if (!cacheProperties.isLocalEnabled() || cacheProperties.getLocalMaximumSize() <= 0) {
            return false;
        }
        return localTtlSecondsFor(cacheType) > 0;
    }

    public <T> T get(BusinessCacheType<T> cacheType, String fullKey) {
        if (!localEnabledFor(cacheType)) {
            return null;
        }
        Cache<String, String> cache = partition(cacheType);
        String payload = cache.getIfPresent(fullKey);
        if (payload == null) {
            return null;
        }
        try {
            return objectMapper.readValue(payload, cacheType.resolve(objectMapper));
        } catch (Exception exception) {
            cache.invalidate(fullKey);
            log.warn("本地业务缓存读取失败，已移除并回源加载: key={}", fullKey, exception);
            return null;
        }
    }

    public long generation() {
        return generation;
    }

    public <T> void putIfCurrent(long expectedGeneration, BusinessCacheType<T> cacheType, String fullKey, T value) {
        if (!localEnabledFor(cacheType) || value == null) {
            return;
        }
        try {
            String payload = objectMapper.writeValueAsString(value);
            synchronized (this) {
                if (generation == expectedGeneration) {
                    partition(cacheType).put(fullKey, payload);
                }
            }
        } catch (Exception exception) {
            log.warn("本地业务缓存写入失败，跳过本地回填: key={}", fullKey, exception);
        }
    }

    public synchronized void evict(BusinessCacheType<?> cacheType, String fullKey) {
        generation++;
        Cache<String, String> cache = partitions.get(cacheType);
        if (cache != null) {
            cache.invalidate(fullKey);
        }
    }

    public synchronized void evictByCacheName(String cacheName, String fullKey) {
        generation++;
        partitions.forEach((cacheType, cache) -> {
            if (cacheType.cacheName().equals(cacheName)) {
                cache.invalidate(fullKey);
            }
        });
    }

    public synchronized void evictPartitionByName(String cacheName) {
        generation++;
        partitions.forEach((cacheType, cache) -> {
            if (cacheType.cacheName().equals(cacheName)) {
                cache.invalidateAll();
            }
        });
    }

    public synchronized void clear() {
        generation++;
        partitions.values().forEach(Cache::invalidateAll);
    }

    public List<Map<String, Object>> partitionStats() {
        return partitions.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(BusinessCacheType::cacheName)))
                .map(entry -> {
                    CacheStats stats = entry.getValue().stats();
                    Map<String, Object> partition = new LinkedHashMap<>();
                    partition.put("cacheName", entry.getKey().cacheName());
                    partition.put("localTtlSeconds", localTtlSecondsFor(entry.getKey()));
                    partition.put("estimatedSize", entry.getValue().estimatedSize());
                    partition.put("hitCount", stats.hitCount());
                    partition.put("missCount", stats.missCount());
                    partition.put("hitRate", stats.hitRate());
                    partition.put("evictionCount", stats.evictionCount());
                    partition.put("loadSuccessCount", stats.loadSuccessCount());
                    partition.put("loadFailureCount", stats.loadFailureCount());
                    partition.put("totalLoadTimeNanos", stats.totalLoadTime());
                    return partition;
                })
                .toList();
    }

    private Cache<String, String> partition(BusinessCacheType<?> cacheType) {
        return partitions.computeIfAbsent(cacheType, ignored -> Caffeine.newBuilder()
                .maximumSize(cacheProperties.getLocalMaximumSize())
                .expireAfterWrite(localTtlSecondsFor(cacheType), TimeUnit.SECONDS)
                .recordStats()
                .build());
    }
}
