package com.panda.framework.cache;

import cn.hutool.core.collection.CollUtil;
import io.lettuce.core.codec.ByteArrayCodec;
import io.lettuce.core.output.IntegerOutput;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.DataType;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.lettuce.LettuceConnection;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 业务缓存 Redis 边界。
 *
 * <p>业务缓存统一以字符串键和无类型标记 JSON 存储；读取方必须提供已注册的 {@link JavaType}。
 * Redis 不承担运行时 Java 类发现职责，因此缓存数据不会携带 {@code @class}。</p>
 *
 * <h2>分区 key 索引</h2>
 * 每个分区维护一个 SET 记录写入过的 key（{@code <prefix>__index:<cacheName>}），
 * 整区失效据此精确删除，代价只与该分区 key 数成正比，与 Redis 键空间总量无关。
 * 索引是加速结构而非权威数据：索引缺失的 key 由各自 TTL 兜底老化，不会永久脏读。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BusinessCacheStore {

    private static final long SCAN_COUNT = 1_000L;
    private static final int DEFAULT_SCAN_KEY_LIMIT = 1_000;
    private static final long DEFAULT_SCAN_DURATION_MILLIS = 500L;
    private static final int DELETE_BATCH_SIZE = 500;
    private static final int INDEX_SCAN_COUNT = 500;
    /**
     * 分区索引集合的最短存活时间（秒）。索引按「本次写入 TTL 的两倍」刷新，
     * 因此索引总是活得比它记录的数据更久。
     */
    private static final long INDEX_MIN_TTL_SECONDS = 3_600L;
    /**
     * 分区 key 索引的命名段。
     *
     * <p>放在 {@code <prefix>__index:<cacheName>}：既不会被分区数据模式
     * {@code <prefix><cacheName>:*} 命中（分区删除不会误删索引本身），
     * 又落在全局模式 {@code <prefix>*} 之内（全量清理会一并回收）。</p>
     */
    private static final String INDEX_SEGMENT = "__index:";

    // 每个命名空间共用一个短期版本；失效或过期后，进行中的回源不能再写入旧数据。
    private static final DefaultRedisScript<String> LOAD_GENERATION = new DefaultRedisScript<>("""
            local generation = redis.call('GET', KEYS[1])
            if generation then return generation end
            redis.call('SET', KEYS[1], ARGV[1], 'EX', 300)
            return ARGV[1]
            """, String.class);

    private static final DefaultRedisScript<Long> WRITE_IF_CURRENT = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 0 end
            redis.call('SET', KEYS[2], ARGV[2], 'EX', ARGV[3])
            redis.call('SADD', KEYS[3], KEYS[2])
            local ttl = redis.call('TTL', KEYS[3])
            if ttl < tonumber(ARGV[4]) then redis.call('EXPIRE', KEYS[3], ARGV[4]) end
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> FORGET_IF_ABSENT = new DefaultRedisScript<>("""
            if redis.call('EXISTS', KEYS[1]) == 0 then return redis.call('SREM', KEYS[2], KEYS[1]) end
            return 0
            """, Long.class);

    private static final DefaultRedisScript<Long> UNLINK_INDEXED = new DefaultRedisScript<>("""
            local deleted = redis.call('UNLINK', unpack(KEYS, 2))
            redis.call('SREM', KEYS[1], unpack(KEYS, 2))
            return deleted
            """, Long.class);

    public record ScanResult(Set<String> keys, long scannedKeys, int scanLimit,
                             boolean scanComplete, long durationMs, boolean timedOut) {
    }

    /**
     * 业务缓存键的非内容元数据。监控只可通过该视图观察键，不得读取缓存负载。
     */
    public record KeyMetadata(DataType dataType, Long ttl, Long memoryUsage,
                              boolean memoryUsageAvailable, String memoryUsageReason) {
    }

    private record MemoryUsageProbe(Long bytes, boolean supported, String reason) {
    }

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final CacheProperties cacheProperties;

    public <T> T get(BusinessCacheType<T> cacheType, String key) {
        Objects.requireNonNull(cacheType, "cacheType");
        requireTypedBusinessKey(cacheType, key);
        return read(key, cacheType.resolve(objectMapper));
    }

    private <T> T read(String key, JavaType valueType) {
        try {
            String payload = stringRedisTemplate.opsForValue().get(key);
            if (payload == null) {
                return null;
            }
            if (payload.contains("\"@class\"")) {
                deleteQuietly(key);
                return null;
            }
            return objectMapper.readValue(payload, valueType);
        } catch (Exception exception) {
            log.warn("业务缓存读取失败，已移除并回源加载: key={}", key, exception);
            deleteQuietly(key);
            return null;
        }
    }

    /**
     * 写入缓存值并在同一次往返里登记分区索引。
     *
     * <p>用 pipeline 而非 Lua：三件事互不依赖判定结果，只需要在同一次网络往返完成，
     * pipeline 足够且比脚本更容易被 Redis 代理/防火墙放行。</p>
     */
    public <T> void setWithTimeout(BusinessCacheType<T> cacheType, String key, T value, long timeout, TimeUnit unit) {
        Objects.requireNonNull(cacheType, "cacheType");
        requireTypedBusinessKey(cacheType, key);
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(unit, "unit");
        if (timeout <= 0) {
            throw new IllegalArgumentException("业务缓存过期时间必须大于 0");
        }
        String payload = serialize(value);
        String indexKey = indexKey(cacheType);
        long seconds = unit.toSeconds(timeout);
        long indexTtlSeconds = Math.max(INDEX_MIN_TTL_SECONDS, seconds * 2);
        run(() -> stringRedisTemplate.executePipelined((RedisCallback<Object>) connection -> {
            connection.stringCommands().setEx(raw(key), Math.max(seconds, 1L), raw(payload));
            connection.setCommands().sAdd(raw(indexKey), raw(key));
            connection.keyCommands().expire(raw(indexKey), indexTtlSeconds);
            return null;
        }), "业务缓存写入失败: key={}", key);
    }

    private String generationKey() {
        return cacheProperties.getKeyPrefix() + "__load_generation";
    }

    public String loadGeneration() {
        try {
            return stringRedisTemplate.execute(LOAD_GENERATION, List.of(generationKey()), UUID.randomUUID().toString());
        } catch (RuntimeException exception) {
            log.warn("无法读取缓存版本，跳过本次回填", exception);
            return null;
        }
    }

    public <T> boolean putIfCurrent(BusinessCacheType<T> type, String key, T value, long seconds, String generation) {
        requireTypedBusinessKey(type, key);
        if (seconds <= 0) {
            throw new IllegalArgumentException("业务缓存过期时间必须大于 0");
        }
        if (generation == null) {
            return false;
        }
        try {
            Long stored = stringRedisTemplate.execute(WRITE_IF_CURRENT,
                    List.of(generationKey(), key, indexKey(type)), generation, serialize(value),
                    Long.toString(seconds), Long.toString(Math.max(INDEX_MIN_TTL_SECONDS, seconds * 2)));
            return Long.valueOf(1).equals(stored);
        } catch (RuntimeException exception) {
            log.warn("业务缓存回填失败: key={}", key, exception);
            return false;
        }
    }

    public boolean deleteStrict(String key) {
        requireBusinessKey(key);
        return Boolean.TRUE.equals(executeStrict(() -> {
            stringRedisTemplate.delete(generationKey());
            boolean deleted = Boolean.TRUE.equals(stringRedisTemplate.delete(key));
            forgetIndexMembers(List.of(key));
            return deleted;
        }, "业务缓存删除失败: key={}", key));
    }

    /**
     * 从所属分区索引中移除已删除的 key。
     *
     * <p>尽力而为：索引成员残留只会让后续整区删除多做一次无效 {@code UNLINK}，
     * 不影响正确性，因此失败不阻断业务删除。</p>
     */
    private void forgetIndexMembers(Collection<String> keys) {
        for (String key : keys) {
            String cacheName = cacheNameOf(key);
            if (cacheName == null) {
                continue;
            }
            try {
                stringRedisTemplate.execute(FORGET_IF_ABSENT, List.of(key, indexKey(cacheName)));
            } catch (Exception exception) {
                log.debug("移除分区索引成员失败: key={}", key, exception);
            }
        }
    }

    /**
     * 按分区索引整区删除，不扫描全局键空间。
     *
     * <p>索引缺失时返回 0 且<b>不退化为全库 SCAN</b>：整区失效的语义是「让本分区
     * 立刻陈旧」，而扫描全局键空间会让一次字典改动随实例规模放大成 O(总键数)。
     * 索引缺失的残余键由各自 TTL 老化。</p>
     */
    public long deleteByPartitionIndexStrict(String cacheName) {
        if (cacheName == null || cacheName.isBlank()) {
            throw new IllegalArgumentException("业务缓存分区名不能为空");
        }
        String indexKey = indexKey(cacheName);
        String cachePrefix = cacheProperties.getKeyPrefix() + cacheName + ":";
        return executeStrict(() -> {
            stringRedisTemplate.delete(generationKey());
            long deletedCount = 0L;
            List<String> batch = new ArrayList<>(DELETE_BATCH_SIZE);
            try (Cursor<String> cursor = stringRedisTemplate.opsForSet().scan(indexKey,
                    ScanOptions.scanOptions().count(INDEX_SCAN_COUNT).build())) {
                while (cursor.hasNext()) {
                    String member = cursor.next();
                    if (!member.startsWith(cachePrefix)) {
                        log.warn("分区索引成员不在预期前缀内，已跳过: index={}, member={}", indexKey, member);
                        continue;
                    }
                    batch.add(member);
                    if (batch.size() >= DELETE_BATCH_SIZE) {
                        deletedCount += unlinkIndexed(indexKey, batch);
                    }
                }
            }
            deletedCount += unlinkIndexed(indexKey, batch);
            return deletedCount;
        }, "业务缓存分区索引删除失败: cache={}", cacheName);
    }

    public long deleteAllStrict(Collection<String> keys) {
        if (CollUtil.isEmpty(keys)) {
            return 0L;
        }
        keys.forEach(this::requireBusinessKey);
        return executeStrict(() -> {
            stringRedisTemplate.delete(generationKey());
            Long deleted = stringRedisTemplate.delete(keys);
            forgetIndexMembers(keys);
            return deleted != null ? deleted : 0L;
        }, "业务缓存批量删除失败");
    }

    public long deleteByPatternStrict(String pattern) {
        requireBusinessPattern(pattern);
        return executeStrict(() -> {
            stringRedisTemplate.delete(generationKey());
            return deleteByPatternInternal(pattern);
        }, "业务缓存批量删除失败: pattern={}", pattern);
    }

    public long clearAllStrict() {
        return deleteByPatternStrict(cacheProperties.getKeyPrefix() + "*");
    }

    public ScanResult scanKeysBounded(String pattern, int limit, long maxDurationMillis) {
        requireBusinessPattern(pattern);
        int effectiveLimit = Math.min(Math.max(limit, 0), DEFAULT_SCAN_KEY_LIMIT);
        long effectiveDurationMillis = Math.max(maxDurationMillis, 1L);
        long startedAt = System.nanoTime();
        long deadline = startedAt + TimeUnit.MILLISECONDS.toNanos(effectiveDurationMillis);
        long scannedKeys = 0L;
        boolean timedOut = false;
        Set<String> keys = new LinkedHashSet<>();

        try (Cursor<String> cursor = stringRedisTemplate.scan(buildScanOptions(pattern))) {
            while (cursor.hasNext()) {
                if (scannedKeys >= effectiveLimit) {
                    break;
                }
                if (System.nanoTime() >= deadline) {
                    timedOut = true;
                    break;
                }
                keys.add(cursor.next());
                scannedKeys++;
            }
            boolean scanComplete = !timedOut && !cursor.hasNext();
            long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
            return new ScanResult(keys, scannedKeys, effectiveLimit, scanComplete, durationMs, timedOut);
        } catch (Exception exception) {
            throw new IllegalStateException("业务缓存有界扫描失败: pattern=" + pattern, exception);
        }
    }

    public KeyMetadata getKeyMetadata(String key) {
        requireBusinessKey(key);
        try {
            if (!Boolean.TRUE.equals(stringRedisTemplate.hasKey(key))) {
                return null;
            }
            DataType dataType = stringRedisTemplate.type(key);
            Long ttl = stringRedisTemplate.getExpire(key);
            MemoryUsageProbe memoryUsage = probeMemoryUsage(key);
            return new KeyMetadata(dataType, ttl, memoryUsage.bytes(), memoryUsage.supported(), memoryUsage.reason());
        } catch (Exception exception) {
            throw new IllegalStateException("业务缓存元数据读取失败: key=" + key, exception);
        }
    }

    private MemoryUsageProbe probeMemoryUsage(String key) {
        try {
            Long bytes = stringRedisTemplate.execute((RedisCallback<Long>) connection ->
                    parseRedisLong(executeMemoryUsage(connection, key)), true);
            return new MemoryUsageProbe(bytes, true, null);
        } catch (Exception exception) {
            log.debug("探测业务缓存 MEMORY USAGE 失败: key={}, reason={}", key, exception.getMessage());
            return new MemoryUsageProbe(null, false, "Redis MEMORY USAGE 命令不可用或无权限");
        }
    }

    /**
     * MEMORY USAGE 返回整数，需暴露底层 Lettuce 连接以指定 IntegerOutput。
     */
    private Object executeMemoryUsage(RedisConnection connection, String key) {
        byte[] rawKey = raw(key);
        if (connection instanceof LettuceConnection lettuceConnection) {
            return lettuceConnection.execute("MEMORY", new IntegerOutput<>(ByteArrayCodec.INSTANCE),
                    "USAGE".getBytes(StandardCharsets.UTF_8), rawKey);
        }
        return connection.execute("MEMORY", "USAGE".getBytes(StandardCharsets.UTF_8), rawKey);
    }

    private Long parseRedisLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof byte[] bytes) {
            try {
                return Long.parseLong(new String(bytes, StandardCharsets.UTF_8));
            } catch (NumberFormatException exception) {
                return null;
            }
        }
        return null;
    }

    private String serialize(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("业务缓存 JSON 序列化失败: " + value.getClass().getName(), exception);
        }
    }

    private long deleteByPatternInternal(String pattern) {
        long deletedCount = 0L;
        List<String> batch = new ArrayList<>(DELETE_BATCH_SIZE);
        try (Cursor<String> cursor = stringRedisTemplate.scan(buildScanOptions(pattern))) {
            while (cursor.hasNext()) {
                batch.add(cursor.next());
                if (batch.size() >= DELETE_BATCH_SIZE) {
                    deletedCount += deleteBatch(batch);
                }
            }
            return deletedCount + deleteBatch(batch);
        } catch (Exception exception) {
            throw new IllegalStateException("业务缓存扫描删除失败: pattern=" + pattern, exception);
        }
    }

    private long deleteBatch(List<String> keys) {
        if (keys.isEmpty()) {
            return 0L;
        }
        Long deleted = stringRedisTemplate.delete(keys);
        keys.clear();
        return deleted != null ? deleted : 0L;
    }

    /**
     * 批量 {@code UNLINK}：把内存释放交给 Redis 后台线程，避免大批量删除阻塞主线程。
     */
    private long unlinkIndexed(String indexKey, List<String> keys) {
        if (keys.isEmpty()) {
            return 0L;
        }
        List<String> scriptKeys = new ArrayList<>(keys.size() + 1);
        scriptKeys.add(indexKey);
        scriptKeys.addAll(keys);
        Long deleted = stringRedisTemplate.execute(UNLINK_INDEXED, scriptKeys);
        keys.clear();
        return Objects.requireNonNull(deleted);
    }

    private byte[] raw(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private String indexKey(BusinessCacheType<?> cacheType) {
        return indexKey(cacheType.cacheName());
    }

    private String indexKey(String cacheName) {
        return cacheProperties.getKeyPrefix() + INDEX_SEGMENT + cacheName;
    }

    /**
     * 从完整业务键解析分区名：{@code <prefix><cacheName>:<rest>}。
     *
     * <p>缓存名本身可含冒号（如 {@code dict:item:all-enabled}），因此按最长的
     * 已注册分区名匹配，而不是简单取第一段。</p>
     */
    private String cacheNameOf(String key) {
        String prefix = cacheProperties.getKeyPrefix();
        if (key == null || !key.startsWith(prefix)) {
            return null;
        }
        String remainder = key.substring(prefix.length());
        if (remainder.startsWith(INDEX_SEGMENT)) {
            return null;
        }
        int best = -1;
        for (String name : BusinessCacheType.registeredCacheNames()) {
            if (remainder.startsWith(name + ":") && name.length() > best) {
                best = name.length();
            }
        }
        return best < 0 ? null : remainder.substring(0, best);
    }

    private ScanOptions buildScanOptions(String pattern) {
        return ScanOptions.scanOptions().match(pattern).count(SCAN_COUNT).build();
    }

    private void deleteQuietly(String key) {
        try {
            stringRedisTemplate.delete(key);
            forgetIndexMembers(List.of(key));
        } catch (Exception exception) {
            log.debug("移除失效业务缓存失败: key={}", key, exception);
        }
    }

    private void run(Runnable action, String logMessage, Object... logArgs) {
        try {
            action.run();
        } catch (Exception exception) {
            log.error(logMessage, logArgs, exception);
        }
    }

    private <T> T executeStrict(Supplier<T> action, String logMessage, Object... logArgs) {
        try {
            return action.get();
        } catch (Exception exception) {
            log.error(logMessage, logArgs, exception);
            if (exception instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException(exception);
        }
    }

    private void requireTypedBusinessKey(BusinessCacheType<?> cacheType, String key) {
        requireBusinessKey(key);
        String expectedPrefix = cacheProperties.getKeyPrefix() + cacheType.cacheName() + ":";
        if (!key.startsWith(expectedPrefix)) {
            throw new IllegalArgumentException("缓存键与类型契约不匹配: " + cacheType.cacheName());
        }
    }

    private void requireBusinessKey(String key) {
        String prefix = cacheProperties.getKeyPrefix();
        if (key == null || key.isBlank() || !key.startsWith(prefix)) {
            throw new IllegalArgumentException("只能操作业务缓存键: " + prefix);
        }
    }

    private void requireBusinessPattern(String pattern) {
        String prefix = cacheProperties.getKeyPrefix();
        if (pattern == null || pattern.isBlank() || !pattern.startsWith(prefix)) {
            throw new IllegalArgumentException("只能扫描业务缓存前缀: " + prefix);
        }
    }
}
