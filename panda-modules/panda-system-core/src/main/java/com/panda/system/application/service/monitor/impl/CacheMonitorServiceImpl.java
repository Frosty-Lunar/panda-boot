package com.panda.system.application.service.monitor.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.NumberUtil;
import com.panda.common.constant.CacheCategory;
import com.panda.common.constant.CacheConstant;
import com.panda.common.exception.BusinessException;
import com.panda.framework.cache.BusinessCacheStore;
import com.panda.framework.cache.CacheProperties;
import com.panda.system.domain.vo.monitor.cache.CacheMonitorSnapshot;
import com.panda.system.application.service.monitor.CacheMonitorService;
import com.panda.system.api.cache.SystemCacheManagementApi;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;

/**
 * 缓存监控服务实现
 */
@Service
@Slf4j
public class CacheMonitorServiceImpl implements CacheMonitorService {

    private final RedisConnectionFactory connectionFactory;
    private final BusinessCacheStore businessCacheStore;
    private final CacheProperties cacheProperties;
    private final SystemCacheManagementApi systemCacheService;

    private final Object baselineMonitor = new Object();
    private CounterBaseline previousBaseline;

    private static final String CACHE_PROVIDER = "Caffeine + Redis";
    private static final int MAX_KEY_SCAN_LIMIT = 1000;
    private static final long MAX_SCAN_DURATION_MILLIS = 500L;
    private static final int MAX_DELETE_KEYS = 1000;

    private static final String INFO_UNAVAILABLE = "Redis INFO 不可用或无权限";

    private record SamplingSnapshot(Set<String> keys, Map<String, Object> metadata,
                                    Map<String, Object> capability, boolean available) {
    }

    private record CacheDiagnostics(Map<String, Object> redisInfo, Map<String, Object> keyspaceStats,
                                    Map<String, Object> performanceStats, Map<String, Object> memoryStats,
                                    Map<String, Object> latencyStats, Map<String, Object> capabilities) {
    }

    private record InfoSection(Properties properties, String reason) {
        private boolean available() {
            return properties != null;
        }
    }

    private record MemoryProbe(boolean supported, Long bytes, String reason) {
    }

    private record LatencySnapshot(Map<String, Object> stats, Map<String, Object> capability) {
    }

    private record CounterBaseline(
            long sampledAt,
            Long totalCommandsProcessed,
            Long keyspaceHitsTotal,
            Long keyspaceMissesTotal) {
    }

    private record IntervalMetrics(Double hitRatePercent, Double commandRatePerSecond) {
        private static IntervalMetrics unavailable() {
            return new IntervalMetrics(null, null);
        }
    }

    public CacheMonitorServiceImpl(RedisConnectionFactory connectionFactory,
                                   BusinessCacheStore businessCacheStore,
                                   CacheProperties cacheProperties,
                                   SystemCacheManagementApi systemCacheService) {
        this.connectionFactory = connectionFactory;
        this.businessCacheStore = businessCacheStore;
        this.cacheProperties = cacheProperties;
        this.systemCacheService = systemCacheService;
    }

    @Override
    public CacheMonitorSnapshot getSnapshot() {
        long sampledAt = System.currentTimeMillis();
        try (RedisConnection connection = connectionFactory.getConnection()) {
            Properties info = connection.info();
            if (info == null || info.isEmpty()) {
                return CacheMonitorSnapshot.unavailable(sampledAt, INFO_UNAVAILABLE);
            }
            return buildSnapshot(info, sampledAt);
        } catch (Exception ignored) {
            return CacheMonitorSnapshot.unavailable(sampledAt, INFO_UNAVAILABLE);
        }
    }

    private String keyPrefix() {
        return cacheProperties.getKeyPrefix();
    }

    private String buildPattern(String cacheName) {
        return CacheConstant.buildPatternWithPrefix(keyPrefix(), cacheName);
    }

    @Override
    public Map<String, Object> getCacheOverview() {
        try {
            long timestamp = System.currentTimeMillis();
            SamplingSnapshot sampling = collectSampling(MAX_KEY_SCAN_LIMIT);
            CacheDiagnostics diagnostics = collectDiagnostics(sampling, timestamp);
            Map<String, Object> overview = new LinkedHashMap<>();
            overview.put("cacheProvider", CACHE_PROVIDER);
            overview.put("sampledKeyCount", sampling.metadata().get("scannedKeys"));
            overview.put("keyPrefix", keyPrefix());
            overview.put("redisConnected", isRedisConnected());
            overview.put("timestamp", timestamp);
            overview.put("keyspaceHits", diagnostics.performanceStats().get("hits"));
            overview.put("keyspaceMisses", diagnostics.performanceStats().get("misses"));
            overview.put("opsPerSec", diagnostics.performanceStats().get("opsPerSec"));
            overview.put("performanceStats", diagnostics.performanceStats());
            overview.put("memoryStats", diagnostics.memoryStats());
            overview.put("capabilities", diagnostics.capabilities());
            overview.put("sampling", sampling.metadata());
            return overview;
        } catch (Exception e) {
            log.error("获取缓存概览失败", e);
            return MapUtil.of("error", "获取缓存概览失败");
        }
    }

    @Override
    public Map<String, Object> getCacheStats() {
        try {
            long timestamp = System.currentTimeMillis();
            SamplingSnapshot sampling = collectSampling(MAX_KEY_SCAN_LIMIT);
            CacheDiagnostics diagnostics = collectDiagnostics(sampling, timestamp);
            long sampledKeyCount = ((Number) sampling.metadata().get("scannedKeys")).longValue();
            long sampledPandaKeyCount = sampling.keys().stream().filter(this::isPandaCacheKey).count();

            Map<String, Object> stats = new LinkedHashMap<>();
            stats.put("sampledKeyCount", sampledKeyCount);
            stats.put("sampledPandaKeyCount", sampledPandaKeyCount);
            stats.put("sampledOtherKeyCount", Math.max(sampledKeyCount - sampledPandaKeyCount, 0L));
            stats.put("businessStats", buildBusinessStats(sampling.keys()));
            stats.put("localCacheStats", systemCacheService.getLocalCacheStats());
            stats.put("redisInfo", diagnostics.redisInfo());
            stats.put("keyspaceStats", diagnostics.keyspaceStats());
            stats.put("performanceStats", diagnostics.performanceStats());
            stats.put("memoryStats", diagnostics.memoryStats());
            stats.put("latencyStats", diagnostics.latencyStats());
            stats.put("capabilities", diagnostics.capabilities());
            stats.put("sampling", sampling.metadata());
            stats.put("timestamp", timestamp);
            return stats;
        } catch (Exception e) {
            log.error("获取缓存统计失败", e);
            return MapUtil.of("error", "获取缓存统计失败");
        }
    }

    @Override
    public Map<String, Object> getCacheConfig() {
        try {
            Map<String, Object> config = MapUtil.builder(new HashMap<String, Object>())
                    .put("cacheProvider", CACHE_PROVIDER)
                    .put("keyPrefix", keyPrefix())
                    .put("redisConfig", Map.of(
                            "provider", "Redis",
                            "defaultTtl", formatTtl(CacheConstant.CACHE_TTL_MEDIUM)
                    ))
                    .put("businessTtl", Map.of(
                            "权限数据", formatTtl(CacheConstant.CACHE_TTL_MEDIUM),
                            "用户/角色数据", formatTtl(CacheConstant.CACHE_TTL_LONG),
                            "菜单数据", formatTtl(CacheConstant.CACHE_TTL_LONG),
                            "字典数据", formatTtl(CacheConstant.CACHE_TTL_EXTRA_LONG)
                    ))
                    .build();
            config.put("timestamp", System.currentTimeMillis());
            return config;
        } catch (Exception e) {
            log.error("获取缓存配置失败", e);
            return MapUtil.of("error", "获取缓存配置失败");
        }
    }

    @Override
    public void clearCache(String cacheName) {
        try {
            String scopedCacheName = normalizeCacheName(cacheName);
            String pattern = buildPattern(scopedCacheName);
            long count = systemCacheService.evictAll(scopedCacheName);
            log.info("清空缓存成功: cacheName={}, pattern={}, deletedCount={}", scopedCacheName, pattern, count);
        } catch (Exception e) {
            log.error("清空缓存失败: {}", cacheName, e);
            throw new RuntimeException("清空缓存失败", e);
        }
    }

    @Override
    public void clearAllCache() {
        try {
            long deletedCount = systemCacheService.clearAll();
            log.info("清空所有缓存成功，共删除{}个键", deletedCount);
        } catch (Exception e) {
            log.error("清空所有缓存失败", e);
            throw new RuntimeException("清空所有缓存失败", e);
        }
    }

    @Override
    public Map<String, Object> getCacheHealth() {
        try {
            long timestamp = System.currentTimeMillis();
            SamplingSnapshot sampling = collectSampling(MAX_KEY_SCAN_LIMIT);
            CacheDiagnostics diagnostics = collectDiagnostics(sampling, timestamp);
            boolean redisConnected = isRedisConnected();
            boolean healthy = redisConnected && sampling.available();

            Map<String, Object> health = new LinkedHashMap<>();
            health.put("redisConnected", redisConnected);
            health.put("sampledKeyCount", sampling.metadata().get("scannedKeys"));
            health.put("cacheHealthy", healthy);
            health.put("status", healthy ? "UP" : "DOWN");
            health.put("message", healthy ? "缓存系统运行正常" : "缓存系统异常");
            health.put("capabilities", diagnostics.capabilities());
            health.put("sampling", sampling.metadata());
            health.put("timestamp", timestamp);
            return health;
        } catch (Exception e) {
            log.error("获取健康状态失败", e);
            return MapUtil.builder(new HashMap<String, Object>())
                    .put("status", "DOWN")
                    .put("message", "健康检查失败")
                    .build();
        }
    }

    @Override
    public Map<String, Object> getKeysByPattern(String pattern, int limit) {
        int safeLimit = normalizeLimit(limit);
        String scopedPattern = normalizePandaPattern(pattern);
        SamplingSnapshot sampling = collectSampling(scopedPattern, safeLimit);
        List<String> keyList = CollUtil.isNotEmpty(sampling.keys())
                ? sampling.keys().stream().toList() : CollUtil.newArrayList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("keys", keyList);
        result.put("sampledKeyCount", sampling.metadata().get("scannedKeys"));
        result.put("pattern", scopedPattern);
        result.put("limit", safeLimit);
        result.put("sampling", sampling.metadata());
        result.put("timestamp", System.currentTimeMillis());
        return result;
    }

    @Override
    public Map<String, Object> getKeyDetail(String keyName) {
        validatePandaCacheKey(keyName);
        BusinessCacheStore.KeyMetadata metadata = businessCacheStore.getKeyMetadata(keyName);
        if (metadata == null) {
            throw new BusinessException("缓存键不存在");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("key", keyName);
        result.put("type", metadata.dataType() != null ? metadata.dataType().code() : "unknown");
        result.put("ttl", metadata.ttl());
        if (metadata.memoryUsageAvailable() && metadata.memoryUsage() != null) {
            result.put("memoryUsage", metadata.memoryUsage());
            result.put("memoryUsageAvailable", true);
        } else {
            result.put("memoryUsageAvailable", false);
            result.put("memoryUsageReason", metadata.memoryUsageReason() == null
                    ? "Redis 命令未返回内存占用" : metadata.memoryUsageReason());
        }
        result.put("timestamp", System.currentTimeMillis());
        return result;
    }

    @Override
    public long clearByPattern(String pattern) {
        String scopedPattern = normalizePandaPattern(pattern);
        BusinessCacheStore.ScanResult scanResult = businessCacheStore.scanKeysBounded(
                scopedPattern, MAX_DELETE_KEYS, MAX_SCAN_DURATION_MILLIS);
        if (!scanResult.scanComplete()) {
            throw new BusinessException("匹配缓存键超过1000条或扫描未完成，请缩小匹配范围");
        }
        return deleteValidatedKeys(scanResult.keys());
    }

    @Override
    public long deleteKeys(List<String> keys) {
        if (CollUtil.isEmpty(keys)) {
            throw new BusinessException("待删除缓存键不能为空");
        }
        if (keys.size() > MAX_DELETE_KEYS) {
            throw new BusinessException("单次最多删除1000个缓存键");
        }
        return deleteValidatedKeys(new java.util.LinkedHashSet<>(keys));
    }

    private long deleteValidatedKeys(java.util.Collection<String> keys) {
        if (CollUtil.isEmpty(keys)) {
            return 0L;
        }
        if (keys.size() > MAX_DELETE_KEYS) {
            throw new BusinessException("单次最多删除1000个缓存键");
        }
        keys.forEach(this::validatePandaCacheKey);
        long deletedCount = systemCacheService.deleteKeys(keys);
        log.info("删除缓存键成功: count={}", deletedCount);
        return deletedCount;
    }

    private String normalizeCacheName(String cacheName) {
        if (cacheName == null || cacheName.isBlank()) {
            throw new IllegalArgumentException("缓存名称不能为空");
        }
        String normalized = cacheName.trim();
        String keyPrefix = keyPrefix();
        if (normalized.startsWith(keyPrefix)) {
            normalized = normalized.substring(keyPrefix.length());
        }
        if (containsRedisGlobMetaCharacter(normalized)) {
            throw new IllegalArgumentException("缓存名称不能包含 Redis 通配符");
        }
        return normalized;
    }

    private boolean containsRedisGlobMetaCharacter(String value) {
        return value.indexOf('*') >= 0
                || value.indexOf('?') >= 0
                || value.indexOf('[') >= 0
                || value.indexOf(']') >= 0
                || value.indexOf('\\') >= 0;
    }

    private int normalizeLimit(int limit) {
        if (limit < 1 || limit > MAX_KEY_SCAN_LIMIT) {
            throw new BusinessException("返回数量必须在1到1000之间");
        }
        return limit;
    }

    private String normalizePandaPattern(String pattern) {
        if (pattern == null || pattern.isBlank()) {
            throw new BusinessException("匹配模式不能为空");
        }
        String normalized = pattern.trim();
        String keyPrefix = keyPrefix();
        if (normalized.startsWith(keyPrefix)) {
            normalized = normalized.substring(keyPrefix.length());
        }
        return keyPrefix + normalized;
    }

    private void validatePandaCacheKey(String key) {
        if (key == null || key.isBlank() || !key.startsWith(keyPrefix())) {
            throw new BusinessException("只能操作 " + keyPrefix() + " 缓存键");
        }
    }

    private String formatTtl(long seconds) {
        if (seconds % 3600L == 0) {
            return (seconds / 3600L) + "小时";
        }
        if (seconds % 60L == 0) {
            return (seconds / 60L) + "分钟";
        }
        return seconds + "秒";
    }

    private boolean isRedisConnected() {
        try (RedisConnection connection = connectionFactory.getConnection()) {
            return "PONG".equals(connection.ping());
        } catch (Exception e) {
            log.warn("Redis连接检查失败", e);
            return false;
        }
    }

    private SamplingSnapshot collectSampling(int limit) {
        return collectSampling(keyPrefix() + "*", limit);
    }

    private SamplingSnapshot collectSampling(String pattern, int limit) {
        long checkedAt = System.currentTimeMillis();
        try {
            BusinessCacheStore.ScanResult result = businessCacheStore.scanKeysBounded(
                    pattern, limit, MAX_SCAN_DURATION_MILLIS);
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("scannedKeys", result.scannedKeys());
            metadata.put("scanLimit", result.scanLimit());
            metadata.put("scanComplete", result.scanComplete());
            metadata.put("durationMs", result.durationMs());
            metadata.put("sampled", !result.scanComplete());
            if (result.timedOut()) {
                metadata.put("reason", "扫描达到时长上限");
            } else if (!result.scanComplete()) {
                metadata.put("reason", "扫描达到键数上限");
            }
            return new SamplingSnapshot(result.keys(), metadata, capability(true, null, checkedAt), true);
        } catch (Exception e) {
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("scannedKeys", 0L);
            metadata.put("scanLimit", Math.min(Math.max(limit, 0), MAX_KEY_SCAN_LIMIT));
            metadata.put("scanComplete", false);
            metadata.put("durationMs", 0L);
            metadata.put("sampled", true);
            metadata.put("reason", "Redis SCAN 不可用或无权限");
            return new SamplingSnapshot(Set.of(), metadata,
                    capability(false, "Redis SCAN 不可用或无权限", checkedAt), false);
        }
    }

    private CacheDiagnostics collectDiagnostics(SamplingSnapshot sampling, long checkedAt) {
        Set<String> sampledKeys = sampling.keys();
        try (RedisConnection connection = connectionFactory.getConnection()) {
            InfoSection server = readInfoSection(connection, "server");
            InfoSection clients = readInfoSection(connection, "clients");
            InfoSection memory = readInfoSection(connection, "memory");
            InfoSection replication = readInfoSection(connection, "replication");
            InfoSection stats = readInfoSection(connection, "stats");
            InfoSection keyspace = readInfoSection(connection, "keyspace");
            InfoSection cluster = readInfoSection(connection, "cluster");
            boolean infoAvailable = server.available() || clients.available() || memory.available()
                    || replication.available() || stats.available() || keyspace.available() || cluster.available();
            MemoryProbe memoryProbe = sampledKeys.isEmpty()
                    ? new MemoryProbe(false, null, "没有可供采样的缓存键")
                    : probeBusinessCacheMemoryUsage(sampledKeys.iterator().next());
            LatencySnapshot latency = readLatency(connection, checkedAt);
            Map<String, Object> capabilities = new LinkedHashMap<>();
            capabilities.put("infoAvailable", capability(infoAvailable,
                    infoAvailable ? null : "Redis INFO 不可用或无权限", checkedAt));
            capabilities.put("latencyAvailable", latency.capability());
            capabilities.put("memoryUsageAvailable", capability(memoryProbe.supported(), memoryProbe.reason(), checkedAt));
            capabilities.put("scanAvailable", sampling.capability());
            return new CacheDiagnostics(
                    buildRedisInfo(server, clients, memory, replication, stats, cluster),
                    buildKeyspaceStats(keyspace),
                    buildPerformanceStats(stats),
                    buildMemoryStats(memory, memoryProbe),
                    latency.stats(),
                    capabilities);
        } catch (Exception e) {
            String reason = "Redis 连接不可用";
            Map<String, Object> capabilities = new LinkedHashMap<>();
            capabilities.put("infoAvailable", capability(false, reason, checkedAt));
            capabilities.put("latencyAvailable", capability(false, reason, checkedAt));
            capabilities.put("memoryUsageAvailable", capability(false, reason, checkedAt));
            capabilities.put("scanAvailable", sampling.capability());
            return new CacheDiagnostics(MapUtil.of("error", reason), unavailableKeyspace(reason),
                    unavailablePerformance(reason), unavailableMemory(reason), unavailableLatency(reason), capabilities);
        }
    }

    private InfoSection readInfoSection(RedisConnection connection, String section) {
        try {
            @SuppressWarnings("deprecation")
            Properties properties = connection.info(section);
            return properties == null
                    ? new InfoSection(null, "Redis INFO " + section + " 未返回数据")
                    : new InfoSection(properties, null);
        } catch (Exception e) {
            log.debug("读取 Redis INFO section 失败: section={}", section);
            return new InfoSection(null, "Redis INFO " + section + " 不可用或无权限");
        }
    }

    private Map<String, Object> buildRedisInfo(InfoSection server, InfoSection clients, InfoSection memory,
                                                InfoSection replication, InfoSection stats, InfoSection cluster) {
        Map<String, Object> info = new LinkedHashMap<>();
        if (server.available()) {
            info.put("version", server.properties().getProperty("redis_version", "unknown"));
            info.put("uptime", server.properties().getProperty("uptime_in_seconds", "0"));
            info.put("process_id", server.properties().getProperty("process_id", "unknown"));
            info.put("tcp_port", server.properties().getProperty("tcp_port", "unknown"));
        }
        if (clients.available()) {
            info.put("connectedClients", clients.properties().getProperty("connected_clients", "0"));
        }
        if (memory.available()) {
            info.put("usedMemory", memory.properties().getProperty("used_memory_human", "unknown"));
            info.put("memFragmentationRatio", memory.properties().getProperty("mem_fragmentation_ratio", "unknown"));
        }
        if (replication.available()) {
            String role = replication.properties().getProperty("role", "unknown");
            info.put("role", role);
            info.put("architecture", determineRedisArchitecture(replication.properties()));
            if ("master".equals(role)) {
                info.put("connectedSlaves", replication.properties().getProperty("connected_slaves", "0"));
            } else if ("slave".equals(role)) {
                info.put("masterHost", replication.properties().getProperty("master_host", "unknown"));
                info.put("masterPort", replication.properties().getProperty("master_port", "unknown"));
                info.put("masterLinkStatus", replication.properties().getProperty("master_link_status", "unknown"));
            }
        }
        if (stats.available()) {
            info.put("keyspaceHits", stats.properties().getProperty("keyspace_hits", "0"));
            info.put("keyspaceMisses", stats.properties().getProperty("keyspace_misses", "0"));
            info.put("opsPerSec", stats.properties().getProperty("instantaneous_ops_per_sec", "0"));
        }
        boolean clusterEnabled = cluster.available() && "1".equals(cluster.properties().getProperty("cluster_enabled"));
        info.put("clusterEnabled", clusterEnabled);
        if (clusterEnabled) {
            info.put("architecture", "集群模式");
        }
        if (info.size() == 1) {
            info.put("error", "Redis INFO 不可用或无权限");
        }
        return info;
    }
    private Map<String, Object> buildPerformanceStats(InfoSection stats) {
        if (!stats.available()) {
            return unavailablePerformance(stats.reason());
        }
        long hits = propertyLong(stats.properties(), "keyspace_hits");
        long misses = propertyLong(stats.properties(), "keyspace_misses");
        Map<String, Object> performance = availableMetric();
        performance.put("opsPerSec", propertyLong(stats.properties(), "instantaneous_ops_per_sec"));
        performance.put("hits", hits);
        performance.put("misses", misses);
        performance.put("hitRate", hits + misses == 0L ? 0D : (double) hits / (hits + misses));
        performance.put("expiredKeys", propertyLong(stats.properties(), "expired_keys"));
        performance.put("evictedKeys", propertyLong(stats.properties(), "evicted_keys"));
        return performance;
    }

    private Map<String, Object> buildMemoryStats(InfoSection memory, MemoryProbe memoryProbe) {
        if (!memory.available()) {
            return unavailableMemory(memory.reason());
        }
        Map<String, Object> memoryStats = availableMetric();
        memoryStats.put("usedMemory", propertyLong(memory.properties(), "used_memory"));
        memoryStats.put("usedMemoryRss", propertyLong(memory.properties(), "used_memory_rss"));
        memoryStats.put("usedMemoryPeak", propertyLong(memory.properties(), "used_memory_peak"));
        memoryStats.put("fragmentationRatio", propertyDouble(memory.properties(), "mem_fragmentation_ratio"));
        memoryStats.put("usedMemoryHuman", memory.properties().getProperty("used_memory_human", "unknown"));
        memoryStats.put("usedMemoryRssHuman", memory.properties().getProperty("used_memory_rss_human", "unknown"));
        memoryStats.put("usedMemoryPeakHuman", memory.properties().getProperty("used_memory_peak_human", "unknown"));
        if (memoryProbe.bytes() != null) {
            memoryStats.put("sampledKeyMemory", memoryProbe.bytes());
        }
        return memoryStats;
    }

    private Map<String, Object> buildKeyspaceStats(InfoSection keyspace) {
        if (!keyspace.available()) {
            return unavailableKeyspace(keyspace.reason());
        }
        List<Map<String, Object>> items = new ArrayList<>();
        keyspace.properties().stringPropertyNames().stream()
                .filter(name -> name.startsWith("db"))
                .sorted()
                .forEach(name -> items.add(parseKeyspaceStat(name, keyspace.properties().getProperty(name))));
        Map<String, Object> result = availableMetric();
        result.put("items", items);
        return result;
    }

    private Map<String, Object> parseKeyspaceStat(String db, String value) {
        Map<String, Long> values = new HashMap<>();
        for (String segment : (value == null ? "" : value).split(",")) {
            String[] pair = segment.split("=", 2);
            if (pair.length == 2) {
                values.put(pair[0], parseLong(pair[1]));
            }
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("db", db);
        item.put("keys", values.getOrDefault("keys", 0L));
        item.put("expires", values.getOrDefault("expires", 0L));
        item.put("avgTtl", values.getOrDefault("avg_ttl", 0L));
        return item;
    }

    private LatencySnapshot readLatency(RedisConnection connection, long checkedAt) {
        try {
            Object raw = connection.execute("LATENCY", "LATEST".getBytes(StandardCharsets.UTF_8));
            List<Map<String, Object>> events = new ArrayList<>();
            for (Object row : asList(raw)) {
                List<?> values = asList(row);
                if (values.size() < 4) {
                    continue;
                }
                Map<String, Object> event = new LinkedHashMap<>();
                event.put("event", redisText(values.get(0)));
                event.put("timestamp", parseRedisLong(values.get(1)));
                event.put("latestMs", parseRedisLong(values.get(2)));
                event.put("maxMs", parseRedisLong(values.get(3)));
                events.add(event);
            }
            Map<String, Object> stats = availableMetric();
            stats.put("events", events);
            return new LatencySnapshot(stats, capability(true, null, checkedAt));
        } catch (Exception e) {
            String reason = "Redis LATENCY 命令不可用或无权限";
            return new LatencySnapshot(unavailableLatency(reason), capability(false, reason, checkedAt));
        }
    }

    private MemoryProbe probeBusinessCacheMemoryUsage(String keyName) {
        try {
            BusinessCacheStore.KeyMetadata metadata = businessCacheStore.getKeyMetadata(keyName);
            if (metadata == null) {
                return new MemoryProbe(false, null, "采样缓存键已不存在");
            }
            return new MemoryProbe(metadata.memoryUsageAvailable(), metadata.memoryUsage(),
                    metadata.memoryUsageReason());
        } catch (Exception e) {
            log.debug("探测业务缓存 MEMORY USAGE 失败: key={}, reason={}", keyName, e.getMessage());
            return new MemoryProbe(false, null, "Redis MEMORY USAGE 命令不可用或无权限");
        }
    }

    private List<?> asList(Object value) {
        if (value instanceof List<?> values) {
            return values;
        }
        if (value instanceof Object[] values) {
            return Arrays.asList(values);
        }
        return List.of();
    }

    private Map<String, Object> unavailablePerformance(String reason) {
        Map<String, Object> result = unavailableMetric(reason);
        result.put("opsPerSec", 0L);
        result.put("hits", 0L);
        result.put("misses", 0L);
        result.put("hitRate", 0D);
        result.put("expiredKeys", 0L);
        result.put("evictedKeys", 0L);
        return result;
    }

    private Map<String, Object> unavailableMemory(String reason) {
        Map<String, Object> result = unavailableMetric(reason);
        result.put("usedMemory", 0L);
        result.put("usedMemoryRss", 0L);
        result.put("usedMemoryPeak", 0L);
        result.put("fragmentationRatio", 0D);
        result.put("usedMemoryHuman", "unknown");
        result.put("usedMemoryRssHuman", "unknown");
        result.put("usedMemoryPeakHuman", "unknown");
        return result;
    }

    private Map<String, Object> unavailableKeyspace(String reason) {
        Map<String, Object> result = unavailableMetric(reason);
        result.put("items", List.of());
        return result;
    }

    private Map<String, Object> unavailableLatency(String reason) {
        Map<String, Object> result = unavailableMetric(reason);
        result.put("events", List.of());
        return result;
    }

    private Map<String, Object> unavailableMetric(String reason) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("available", false);
        result.put("reason", reason == null ? "Redis 指标不可用" : reason);
        return result;
    }

    private Map<String, Object> availableMetric() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("available", true);
        return result;
    }

    private Map<String, Object> capability(boolean supported, String reason, long checkedAt) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("supported", supported);
        if (reason != null) {
            result.put("reason", reason);
        }
        result.put("checkedAt", checkedAt);
        return result;
    }

    private List<Map<String, Object>> buildBusinessStats(Set<String> sampledKeys) {
        List<Map<String, Object>> businessStats = new ArrayList<>(CacheCategory.values().length);
        for (CacheCategory category : CacheCategory.values()) {
            String categoryPattern = buildPattern(category.getKey());
            String categoryPrefix = categoryPattern.substring(0, categoryPattern.length() - 1);
            long count = sampledKeys.stream().filter(key -> key.startsWith(categoryPrefix)).count();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", category.getKey());
            item.put("labelKey", category.getLabelKey());
            item.put("count", count);
            businessStats.add(item);
        }
        return businessStats;
    }

    private boolean isPandaCacheKey(String key) {
        return key.startsWith(keyPrefix());
    }

    private long propertyLong(Properties properties, String key) {
        return parseLong(properties.getProperty(key));
    }

    private double propertyDouble(Properties properties, String key) {
        try {
            return Double.parseDouble(properties.getProperty(key, "0"));
        } catch (NumberFormatException e) {
            return 0D;
        }
    }

    private long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private Long parseRedisLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof byte[] bytes) {
            try {
                return Long.parseLong(new String(bytes, StandardCharsets.UTF_8));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private String redisText(Object value) {
        return value instanceof byte[] bytes ? new String(bytes, StandardCharsets.UTF_8) : String.valueOf(value);
    }

    private String determineRedisArchitecture(Properties replicationInfo) {
        String role = replicationInfo.getProperty("role", "unknown");
        if ("slave".equals(role)) {
            return "主从模式（从节点）";
        }
        int slaveCount = NumberUtil.parseInt(replicationInfo.getProperty("connected_slaves", "0"));
        return slaveCount > 0 ? "主从模式（主节点）" : "单机模式";
    }

    private CacheMonitorSnapshot buildSnapshot(Properties info, long sampledAt) {
        CacheMonitorSnapshot.Status status = new CacheMonitorSnapshot.Status(
                snapshotHasAny(info, "redis_version", "uptime_in_seconds"),
                snapshotMissingReason(info, "server", "redis_version", "uptime_in_seconds"),
                snapshotPropertyText(info, "redis_version"),
                snapshotPropertyLong(info, "uptime_in_seconds"));
        Long totalCommands = snapshotPropertyLong(info, "total_commands_processed");
        Long hits = snapshotPropertyLong(info, "keyspace_hits");
        Long misses = snapshotPropertyLong(info, "keyspace_misses");
        IntervalMetrics interval = calculateInterval(sampledAt, totalCommands, hits, misses);
        CacheMonitorSnapshot.Throughput throughput = new CacheMonitorSnapshot.Throughput(
                snapshotHasAny(info, "instantaneous_ops_per_sec", "total_commands_processed", "keyspace_hits", "keyspace_misses"),
                snapshotMissingReason(info, "stats", "instantaneous_ops_per_sec", "total_commands_processed", "keyspace_hits", "keyspace_misses"),
                snapshotPropertyLong(info, "instantaneous_ops_per_sec"),
                totalCommands,
                hits,
                misses,
                interval.hitRatePercent(),
                interval.commandRatePerSecond());
        CacheMonitorSnapshot.Keyspace keyspace = buildKeyspace(info);
        CacheMonitorSnapshot.Memory memory = buildMemory(info);
        CacheMonitorSnapshot.Clients clients = new CacheMonitorSnapshot.Clients(
                snapshotHasAny(info, "connected_clients", "blocked_clients", "rejected_connections"),
                snapshotMissingReason(info, "clients", "connected_clients", "blocked_clients", "rejected_connections"),
                snapshotPropertyLong(info, "connected_clients"),
                snapshotPropertyLong(info, "blocked_clients"),
                snapshotPropertyLong(info, "rejected_connections"));
        CacheMonitorSnapshot.Events events = new CacheMonitorSnapshot.Events(
                snapshotHasAny(info, "expired_keys", "evicted_keys"),
                snapshotMissingReason(info, "stats", "expired_keys", "evicted_keys"),
                snapshotPropertyLong(info, "expired_keys"),
                snapshotPropertyLong(info, "evicted_keys"));
        CacheMonitorSnapshot.Persistence persistence = new CacheMonitorSnapshot.Persistence(
                snapshotHasAny(info, "rdb_bgsave_in_progress", "rdb_last_save_time", "rdb_last_bgsave_status",
                        "aof_enabled", "aof_rewrite_in_progress", "aof_last_bgrewrite_status"),
                snapshotMissingReason(info, "persistence", "rdb_bgsave_in_progress", "rdb_last_save_time",
                        "rdb_last_bgsave_status", "aof_enabled", "aof_rewrite_in_progress", "aof_last_bgrewrite_status"),
                snapshotPropertyBoolean(info, "rdb_bgsave_in_progress"),
                snapshotPropertyLong(info, "rdb_last_save_time"),
                snapshotPropertyText(info, "rdb_last_bgsave_status"),
                snapshotPropertyBoolean(info, "aof_enabled"),
                snapshotPropertyBoolean(info, "aof_rewrite_in_progress"),
                snapshotPropertyText(info, "aof_last_bgrewrite_status"));
        CacheMonitorSnapshot.Replication replication = new CacheMonitorSnapshot.Replication(
                snapshotHasAny(info, "role", "connected_slaves", "connected_replicas", "master_link_status"),
                snapshotMissingReason(info, "replication", "role", "connected_slaves", "connected_replicas", "master_link_status"),
                snapshotPropertyText(info, "role"),
                snapshotFirstPresent(snapshotPropertyLong(info, "connected_replicas"), snapshotPropertyLong(info, "connected_slaves")),
                snapshotPropertyText(info, "master_link_status"));
        return new CacheMonitorSnapshot(true, null, sampledAt, status, throughput, keyspace, memory,
                clients, events, persistence, replication);
    }

    private CacheMonitorSnapshot.Keyspace buildKeyspace(Properties info) {
        List<CacheMonitorSnapshot.Database> databases = new ArrayList<>();
        for (String name : info.stringPropertyNames()) {
            if (!name.matches("db\\d+")) {
                continue;
            }
            Map<String, Long> values = snapshotParseKeyspaceValue(info.getProperty(name));
            databases.add(new CacheMonitorSnapshot.Database(
                    name,
                    values.get("keys"),
                    values.get("expires"),
                    values.get("avg_ttl")));
        }
        databases.sort(Comparator.comparing(CacheMonitorSnapshot.Database::database));
        boolean available = !databases.isEmpty();
        return new CacheMonitorSnapshot.Keyspace(
                available,
                available ? null : "Redis INFO keyspace 未返回数据库统计",
                List.copyOf(databases),
                snapshotSumWhenComplete(databases, CacheMonitorSnapshot.Database::keys),
                snapshotSumWhenComplete(databases, CacheMonitorSnapshot.Database::expires));
    }

    private CacheMonitorSnapshot.Memory buildMemory(Properties info) {
        Long maxMemoryBytes = snapshotPropertyLong(info, "maxmemory");
        Boolean unlimited = maxMemoryBytes == null ? null : maxMemoryBytes == 0L;
        Long usedMemoryBytes = snapshotPropertyLong(info, "used_memory");
        Double pressurePercent = maxMemoryBytes == null || maxMemoryBytes <= 0L || usedMemoryBytes == null
                ? null
                : snapshotRoundPercent((double) usedMemoryBytes / maxMemoryBytes * 100D);
        return new CacheMonitorSnapshot.Memory(
                snapshotHasAny(info, "used_memory", "used_memory_dataset", "used_memory_overhead", "used_memory_rss",
                        "used_memory_peak", "maxmemory", "maxmemory_policy"),
                snapshotMissingReason(info, "memory", "used_memory", "used_memory_dataset", "used_memory_overhead",
                        "used_memory_rss", "used_memory_peak", "maxmemory", "maxmemory_policy"),
                usedMemoryBytes,
                snapshotPropertyLong(info, "used_memory_dataset"),
                snapshotPropertyLong(info, "used_memory_overhead"),
                snapshotPropertyLong(info, "used_memory_rss"),
                snapshotPropertyLong(info, "used_memory_peak"),
                maxMemoryBytes,
                unlimited,
                pressurePercent,
                snapshotPropertyText(info, "maxmemory_policy"));
    }

    private IntervalMetrics calculateInterval(long sampledAt, Long totalCommands, Long hits, Long misses) {
        CounterBaseline current = new CounterBaseline(sampledAt, totalCommands, hits, misses);
        synchronized (baselineMonitor) {
            CounterBaseline previous = previousBaseline;
            previousBaseline = current;
            if (previous == null || sampledAt <= previous.sampledAt() || countersRegressed(previous, current)) {
                return IntervalMetrics.unavailable();
            }
            double elapsedSeconds = (sampledAt - previous.sampledAt()) / 1000D;
            if (elapsedSeconds <= 0D) {
                return IntervalMetrics.unavailable();
            }
            Double commandRate = snapshotDelta(previous.totalCommandsProcessed(), current.totalCommandsProcessed()) == null
                    ? null
                    : snapshotRound((double) snapshotDelta(previous.totalCommandsProcessed(), current.totalCommandsProcessed()) / elapsedSeconds);
            Long hitDelta = snapshotDelta(previous.keyspaceHitsTotal(), current.keyspaceHitsTotal());
            Long missDelta = snapshotDelta(previous.keyspaceMissesTotal(), current.keyspaceMissesTotal());
            Double hitRate = hitDelta == null || missDelta == null || hitDelta + missDelta <= 0L
                    ? null
                    : snapshotRoundPercent((double) hitDelta / (hitDelta + missDelta) * 100D);
            return new IntervalMetrics(hitRate, commandRate);
        }
    }

    private boolean countersRegressed(CounterBaseline previous, CounterBaseline current) {
        return snapshotRegressed(previous.totalCommandsProcessed(), current.totalCommandsProcessed())
                || snapshotRegressed(previous.keyspaceHitsTotal(), current.keyspaceHitsTotal())
                || snapshotRegressed(previous.keyspaceMissesTotal(), current.keyspaceMissesTotal());
    }

    private boolean snapshotRegressed(Long previous, Long current) {
        return previous != null && current != null && current < previous;
    }

    private Long snapshotDelta(Long previous, Long current) {
        if (previous == null || current == null || current < previous) {
            return null;
        }
        return current - previous;
    }

    private Map<String, Long> snapshotParseKeyspaceValue(String value) {
        Map<String, Long> values = new HashMap<>();
        if (value == null || value.isBlank()) {
            return values;
        }
        for (String entry : value.split(",")) {
            String[] parts = entry.split("=", 2);
            if (parts.length == 2) {
                Long parsed = snapshotParseLong(parts[1]);
                if (parsed != null) {
                    values.put(parts[0], parsed);
                }
            }
        }
        return values;
    }

    private Long snapshotSumWhenComplete(List<CacheMonitorSnapshot.Database> databases,
                                 Function<CacheMonitorSnapshot.Database, Long> extractor) {
        if (databases.isEmpty()) {
            return null;
        }
        long sum = 0L;
        for (CacheMonitorSnapshot.Database database : databases) {
            Long value = extractor.apply(database);
            if (value == null) {
                return null;
            }
            sum += value;
        }
        return sum;
    }

    private boolean snapshotHasAny(Properties info, String... fields) {
        for (String field : fields) {
            if (info.containsKey(field)) {
                return true;
            }
        }
        return false;
    }

    private String snapshotMissingReason(Properties info, String section, String... fields) {
        return snapshotHasAny(info, fields) ? null : "Redis INFO " + section + " 未返回相关字段";
    }

    private Long snapshotPropertyLong(Properties info, String key) {
        return snapshotParseLong(info.getProperty(key));
    }

    private Long snapshotParseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Boolean snapshotPropertyBoolean(Properties info, String key) {
        String value = snapshotPropertyText(info, key);
        if (value == null) {
            return null;
        }
        if ("1".equals(value) || "yes".equalsIgnoreCase(value) || "true".equalsIgnoreCase(value)) {
            return true;
        }
        if ("0".equals(value) || "no".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value)) {
            return false;
        }
        return null;
    }

    private String snapshotPropertyText(Properties info, String key) {
        String value = info.getProperty(key);
        return value == null || value.isBlank() ? null : value;
    }

    private <T> T snapshotFirstPresent(T preferred, T fallback) {
        return preferred == null ? fallback : preferred;
    }

    private double snapshotRoundPercent(double value) {
        return snapshotRound(value);
    }

    private double snapshotRound(double value) {
        return Math.round(value * 100D) / 100D;
    }
}
