package com.panda.system.application.service;

import com.panda.common.constant.CacheConstant;
import com.panda.framework.cache.BusinessCacheStore;
import com.panda.framework.cache.BusinessCacheType;
import com.panda.framework.cache.CacheProperties;
import com.panda.system.api.cache.SystemCacheInvalidationApi;
import com.panda.system.api.cache.SystemCacheManagementApi;
import com.panda.system.application.service.cache.CacheInvalidationBroadcaster;
import com.panda.system.application.service.cache.LocalBusinessCache;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Predicate;
import java.util.function.LongSupplier;

/**
 * 系统统一二级缓存服务。
 * <p>优先读取进程内 Caffeine 一级缓存，未命中时读取 Redis 二级缓存，仍未命中再加载数据源并回填两级缓存。</p>
 *
 * <p>职责边界：本类只负责读穿编排、驱逐编排与读路径漏斗指标；
 * L1 分区容器由 {@link LocalBusinessCache} 管理，跨实例失效广播由
 * {@link CacheInvalidationBroadcaster} 负责，消费端在 {@link #handleInvalidationMessage} 解析。</p>
 */
@Service
@Slf4j
public class SystemCacheService implements SystemCacheManagementApi, SystemCacheInvalidationApi {

    private static final int LOCK_STRIPES = 256;

    private final BusinessCacheStore businessCacheStore;
    private final CacheProperties cacheProperties;
    private final LocalBusinessCache localCache;
    private final CacheInvalidationBroadcaster invalidationBroadcaster;
    private final ReentrantLock[] keyLocks = createKeyLocks();
    // 读路径漏斗计数（自进程启动累计）：L2 命中 / L2 未命中 / 回源加载次数
    private final LongAdder redisHitCount = new LongAdder();
    private final LongAdder redisMissCount = new LongAdder();
    private final LongAdder loaderLoadCount = new LongAdder();

    public SystemCacheService(BusinessCacheStore businessCacheStore, CacheProperties cacheProperties, RedisConnectionFactory connectionFactory, ObjectMapper objectMapper) {
        this.businessCacheStore = businessCacheStore;
        this.cacheProperties = cacheProperties;
        this.localCache = new LocalBusinessCache(cacheProperties, objectMapper);
        this.invalidationBroadcaster = new CacheInvalidationBroadcaster(cacheProperties, connectionFactory);
    }

    private static ReentrantLock[] createKeyLocks() {
        ReentrantLock[] locks = new ReentrantLock[LOCK_STRIPES];
        for (int index = 0; index < locks.length; index++) {
            locks[index] = new ReentrantLock();
        }
        return locks;
    }

    private ReentrantLock lockFor(String key) {
        return keyLocks[Math.floorMod(key.hashCode(), keyLocks.length)];
    }

    private String buildKey(BusinessCacheType<?> cacheType, String key) {
        return CacheConstant.buildKeyWithPrefix(cacheProperties.getKeyPrefix(), cacheType.cacheName(), key);
    }

    // ==================== Invalidation channel ====================

    @Override
    public String getInvalidationChannel() {
        return invalidationBroadcaster.channel();
    }

    /**
     * 消费其他实例的失效广播。
     * 帧格式：{@code ALL} / {@code CACHE\t<cacheName>} / {@code KEY\t<cacheName>\t<fullKey>}。
     */
    @Override
    public void handleInvalidationMessage(String payload) {
        if (payload == null || payload.isBlank()) {
            return;
        }
        String[] parts = payload.split("\\t", 3);
        if ("ALL".equals(parts[0])) {
            localCache.clear();
            return;
        }
        if (parts.length == 2 && "CACHE".equals(parts[0])) {
            localCache.evictPartitionByName(parts[1]);
            return;
        }
        if (parts.length == 3 && "KEY".equals(parts[0])) {
            localCache.evictByCacheName(parts[1], parts[2]);
        }
    }

    // ==================== Read: Caffeine → Redis → DB → 回填 ====================

    public <T> T getOrLoad(BusinessCacheType<T> cacheType, String key, Loader<T> loader, long ttlSeconds) {
        return getOrLoad(cacheType, key, loader, ttlSeconds, Objects::nonNull);
    }

    /**
     * 读取带结构契约的缓存。
     *
     * <p>JSON 反序列化对未知字段和缺失字段通常不会报错，升级后的 VO 因此可能变成
     * “对象存在但关键字段为 null”的残缺缓存。校验失败时缓存会被精准驱逐并回源，
     * 不将静默损坏的数据继续暴露给调用方。</p>
     */
    public <T> T getOrLoad(BusinessCacheType<T> cacheType, String key, Loader<T> loader, long ttlSeconds,
                           Predicate<? super T> cacheValueValidator) {
        Objects.requireNonNull(cacheType, "cacheType");
        Objects.requireNonNull(loader, "loader");
        Objects.requireNonNull(cacheValueValidator, "cacheValueValidator");
        String fullKey = buildKey(cacheType, key);

        T result = probeCacheTiers(cacheType, fullKey, cacheValueValidator, false);
        if (result != null) {
            return result;
        }

        ReentrantLock lock = lockFor(fullKey);
        lock.lock();
        try {
            result = probeCacheTiers(cacheType, fullKey, cacheValueValidator, true);
            if (result != null) {
                return result;
            }

            long localGeneration = localCache.generation();
            String generation = TransactionSynchronizationManager.isActualTransactionActive()
                    ? null : businessCacheStore.loadGeneration();
            result = loader.load();
            loaderLoadCount.increment();
            if (result == null) {
                return null;
            }
            if (cacheValueValidator.test(result)) {
                if (generation != null && businessCacheStore.putIfCurrent(cacheType, fullKey, result,
                        withTtlJitter(ttlSeconds), generation)) {
                    localCache.putIfCurrent(localGeneration, cacheType, fullKey, result);
                }
            } else {
                log.warn("业务缓存回源数据不满足结构契约，跳过回填: key={}", fullKey);
            }
            return result;
        } finally {
            lock.unlock();
        }
    }

    public <T> T getOrLoad(BusinessCacheType<T> cacheType, String key, Loader<T> loader) {
        return getOrLoad(cacheType, key, loader, CacheConstant.CACHE_TTL_MEDIUM);
    }

    /**
     * 依序探测 L1 → L2，命中但结构校验失败时精准驱逐并继续向下探。
     *
     * @param countMissOnAbsent 锁内双重检查时传 {@code true}：L2 为空计入未命中漏斗
     *                          （锁外乐观探测只统计命中，避免并发读重复计 miss）
     */
    private <T> T probeCacheTiers(BusinessCacheType<T> cacheType, String fullKey,
                                  Predicate<? super T> cacheValueValidator, boolean countMissOnAbsent) {
        T local = localCache.get(cacheType, fullKey);
        if (local != null) {
            if (cacheValueValidator.test(local)) {
                return local;
            }
            evictInvalidCacheValue(cacheType, fullKey);
        }

        long localGeneration = localCache.generation();
        T remote = businessCacheStore.get(cacheType, fullKey);
        if (remote == null) {
            if (countMissOnAbsent) {
                redisMissCount.increment();
            }
            return null;
        }
        redisHitCount.increment();
        if (cacheValueValidator.test(remote)) {
            localCache.putIfCurrent(localGeneration, cacheType, fullKey, remote);
            return remote;
        }
        evictInvalidCacheValue(cacheType, fullKey);
        return null;
    }

    private void evictInvalidCacheValue(BusinessCacheType<?> cacheType, String fullKey) {
        try {
            evictFullKey(cacheType, fullKey);
            log.warn("业务缓存结构校验失败，已移除并回源加载: key={}", fullKey);
        } catch (RuntimeException exception) {
            // 缓存删除失败不应阻断业务回源；下次读取仍会再次执行校验。
            log.warn("业务缓存结构校验失败，但移除缓存失败，将直接回源: key={}", fullKey, exception);
        }
    }

    // ==================== Stats: 本地缓存与读路径漏斗 ====================

    /**
     * 本进程视角的缓存指标：各分区 L1(Caffeine)命中率 + L2 命中/回源计数。
     * 多实例部署时各实例独立累计，监控端应按实例采集。
     */
    @Override
    public Map<String, Object> getLocalCacheStats() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("localEnabled", cacheProperties.isLocalCacheEnabled());
        result.put("localTtlSeconds", cacheProperties.getLocalTtlSeconds());
        result.put("localMaximumSize", cacheProperties.getLocalMaximumSize());
        result.put("partitions", localCache.partitionStats());
        result.put("redisHitTotal", redisHitCount.sum());
        result.put("redisMissTotal", redisMissCount.sum());
        result.put("loaderLoadTotal", loaderLoadCount.sum());
        result.put("timestamp", System.currentTimeMillis());
        return result;
    }

    // ==================== Evict: Caffeine + Redis 清除 ====================

    public void evict(BusinessCacheType<?> cacheType, String key) {
        Objects.requireNonNull(cacheType, "cacheType");
        evictFullKey(cacheType, buildKey(cacheType, key));
    }

    private void evictFullKey(BusinessCacheType<?> cacheType, String fullKey) {
        try {
            businessCacheStore.deleteStrict(fullKey);
        } finally {
            localCache.evict(cacheType, fullKey);
        }
        invalidationBroadcaster.publishKey(cacheType.cacheName(), fullKey);
    }

    /**
     * 整分区失效走分区索引，不扫描全局键空间。
     *
     * <p>分区索引的成员即该分区写入过的 key，因此删除代价与实例规模无关；
     * 索引缺失的 key 由各自 TTL 兜底老化。</p>
     */
    @Override
    public long evictAll(String cacheName) {
        Objects.requireNonNull(cacheName, "cacheName");
        long deletedCount;
        try {
            deletedCount = businessCacheStore.deleteByPartitionIndexStrict(cacheName);
        } finally {
            localCache.evictPartitionByName(cacheName);
        }
        invalidationBroadcaster.publishPartition(cacheName);
        return deletedCount;
    }

    public long evictAll(BusinessCacheType<?> cacheType) {
        Objects.requireNonNull(cacheType, "cacheType");
        return evictAll(cacheType.cacheName());
    }

    public long evictAll(BusinessCacheType<?>... cacheTypes) {
        long deletedCount = 0;
        for (BusinessCacheType<?> cacheType : cacheTypes) {
            deletedCount += evictAll(cacheType);
        }
        return deletedCount;
    }

    public long deleteByPattern(String pattern) {
        return evictAcrossPartitions(() -> businessCacheStore.deleteByPatternStrict(pattern));
    }

    @Override
    public long deleteKeys(Collection<String> keys) {
        return evictAcrossPartitions(() -> businessCacheStore.deleteAllStrict(keys));
    }

    @Override
    public long clearAll() {
        return evictAcrossPartitions(businessCacheStore::clearAllStrict);
    }

    private long evictAcrossPartitions(LongSupplier deleteRemote) {
        long deleted;
        try {
            deleted = deleteRemote.getAsLong();
        } finally {
            localCache.clear();
        }
        invalidationBroadcaster.publishAll();
        return deleted;
    }

    private long withTtlJitter(long ttlSeconds) {
        if (ttlSeconds <= 60) {
            return ttlSeconds;
        }
        long jitterBound = Math.max(1L, ttlSeconds / 20L);
        return ttlSeconds + ThreadLocalRandom.current().nextLong(jitterBound + 1L);
    }

    @FunctionalInterface
    public interface Loader<T> {
        T load();
    }
}
