package com.panda.framework.cache;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 分区索引的真实 Redis 验证。
 *
 * <p>需要隔离的 Redis 实例，运行方式与其它 Redis 集成测试一致：
 * {@code -Dpanda.redis.integration.enabled=true -Dpanda.redis.integration.port=<port>}。</p>
 *
 * <p>本测试<b>不使用 {@code FLUSHDB}</b>：它可能跑在共享开发库上。
 * 所有键都落在一次性随机命名空间内，清理只针对该命名空间。</p>
 */
@EnabledIfSystemProperty(named = "panda.redis.integration.enabled", matches = "true")
class BusinessCacheStorePartitionIndexIntegrationTest {

    /** 每次运行一个全新命名空间，确保清理边界精确可判。 */
    private static final String NAMESPACE =
            "PANDATEST" + UUID.randomUUID().toString().replace("-", "");
    private static final String PREFIX = NAMESPACE + ":CACHE:";
    private static final BusinessCacheType<List<String>> SAMPLE =
            BusinessCacheType.list("sample", String.class);
    private static final BusinessCacheType<List<String>> OTHER =
            BusinessCacheType.list("other", String.class);

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redisTemplate;
    private static BusinessCacheStore store;

    /** 每个测试用独立分区，避免共享同一索引集合造成顺序依赖。 */
    private static BusinessCacheType<List<String>> partition(String suffix) {
        return BusinessCacheType.list("sample-" + suffix, String.class);
    }

    private static String indexKeyOf(BusinessCacheType<?> type) {
        return PREFIX + "__index:" + type.cacheName();
    }

    @BeforeAll
    static void connect() {
        int port = Integer.getInteger("panda.redis.integration.port", 6379);
        connectionFactory = new LettuceConnectionFactory("127.0.0.1", port);
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();
        assertEquals("PONG", connectionFactory.getConnection().ping(), "Redis must be reachable");

        store = new BusinessCacheStore(redisTemplate, JsonMapper.builder().build(), scopedProperties());
    }

    @AfterAll
    static void disconnect() {
        deleteNamespace();
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    /** 把缓存前缀固定到本次测试命名空间，避免触碰真实业务键。 */
    private static CacheProperties scopedProperties() {
        return new CacheProperties() {
            @Override
            public String getKeyPrefix() {
                return PREFIX;
            }
        };
    }

    /** 只删除本测试命名空间下的键，不动共享库里的其它数据。 */
    private static List<String> deleteNamespace() {
        List<String> deleted = new ArrayList<>();
        try (var cursor = redisTemplate.scan(ScanOptions.scanOptions()
                .match(NAMESPACE + "*").count(1_000).build())) {
            while (cursor.hasNext()) {
                deleted.add(cursor.next());
            }
        }
        if (!deleted.isEmpty()) {
            redisTemplate.delete(deleted);
        }
        return deleted;
    }

    private static String key(String cacheName, String suffix) {
        return PREFIX + cacheName + ":" + suffix;
    }

    private static String indexKey(String cacheName) {
        return PREFIX + "__index:" + cacheName;
    }

    @Test
    void independentInstancesCannotPublishLoadsStartedBeforeInvalidation() {
        var writer = new BusinessCacheStore(redisTemplate, JsonMapper.builder().build(), scopedProperties());
        var type = partition("generation");
        String key = key(type.cacheName(), "42");
        String first = store.loadGeneration();
        writer.deleteStrict(key);
        assertFalse(store.putIfCurrent(type, key, List.of("stale"), 300, first));

        String second = store.loadGeneration();
        writer.deleteByPartitionIndexStrict(type.cacheName());
        assertFalse(store.putIfCurrent(type, key, List.of("stale"), 300, second));
        assertTrue(store.putIfCurrent(type, key, List.of("fresh"), 300, store.loadGeneration()));
        assertEquals(List.of("fresh"), writer.get(type, key));
    }

    @Test
    @DisplayName("写入后键同时登记进分区索引")
    void writeRegistersIndexMember() {
        BusinessCacheType<List<String>> type = partition("write");
        store.setWithTimeout(type, key(type.cacheName(), "1"), List.of("a"), 300L, TimeUnit.SECONDS);

        Set<String> members = redisTemplate.opsForSet().members(indexKeyOf(type));
        assertEquals(Set.of(key(type.cacheName(), "1")), members);
    }

    @Test
    @DisplayName("按分区索引删除只清掉本分区的键")
    void partitionEvictionRemovesOnlyThatPartition() {
        BusinessCacheType<List<String>> type = partition("evict");
        BusinessCacheType<List<String>> other = BusinessCacheType.list("other-" + type.cacheName(), String.class);
        store.setWithTimeout(type, key(type.cacheName(), "1"), List.of("a"), 300L, TimeUnit.SECONDS);
        store.setWithTimeout(type, key(type.cacheName(), "2"), List.of("b"), 300L, TimeUnit.SECONDS);
        store.setWithTimeout(other, key(other.cacheName(), "1"), List.of("c"), 300L, TimeUnit.SECONDS);

        assertEquals(2L, store.deleteByPartitionIndexStrict(type.cacheName()));

        assertNull(redisTemplate.opsForValue().get(key(type.cacheName(), "1")));
        assertNull(redisTemplate.opsForValue().get(key(type.cacheName(), "2")));
        assertEquals("[\"c\"]", redisTemplate.opsForValue().get(key(other.cacheName(), "1")));
        // 索引本身在删除后清空，避免残留
        assertFalse(Boolean.TRUE.equals(redisTemplate.hasKey(indexKeyOf(type))));
    }

    @Test
    @DisplayName("大批量分区删除分批执行且不漏键")
    void partitionEvictionHandlesMoreKeysThanOneBatch() {
        BusinessCacheType<List<String>> type = partition("batch");
        int total = 1_200;
        for (int index = 0; index < total; index++) {
            store.setWithTimeout(type, key(type.cacheName(), String.valueOf(index)),
                    List.of("v"), 300L, TimeUnit.SECONDS);
        }

        assertEquals(total, store.deleteByPartitionIndexStrict(type.cacheName()));
        assertNull(redisTemplate.opsForValue().get(key(type.cacheName(), "0")));
        assertNull(redisTemplate.opsForValue().get(key(type.cacheName(), String.valueOf(total - 1))));
    }

    @Test
    @DisplayName("单键删除同步移除索引成员，避免索引膨胀")
    void singleKeyDeleteForgetsIndexMember() {
        BusinessCacheType<List<String>> type = partition("single");
        String target = key(type.cacheName(), "42");
        store.setWithTimeout(type, target, List.of("a"), 300L, TimeUnit.SECONDS);
        assertTrue(store.deleteStrict(target));

        assertFalse(redisTemplate.opsForSet().members(indexKeyOf(type)).contains(target));
    }

    @Test
    @DisplayName("索引缺失时退化为 0 删除，但绝不扫描全库")
    void missingIndexDoesNotScan() {
        // 直接写数据但不登记索引，模拟索引丢失（本测试分区从未被写入过）
        BusinessCacheType<List<String>> type = partition("noindex");
        redisTemplate.opsForValue().set(key(type.cacheName(), "orphan"), "[\"x\"]", 300L, TimeUnit.SECONDS);

        assertEquals(0L, store.deleteByPartitionIndexStrict(type.cacheName()));
        // 孤儿键保留，由 TTL 兜底
        assertEquals("[\"x\"]", redisTemplate.opsForValue().get(key(type.cacheName(), "orphan")));
    }

    @Test
    @DisplayName("全量清理模式覆盖分区索引键，索引不成为泄漏")
    void clearAllAlsoRemovesIndexKeys() {
        BusinessCacheType<List<String>> type = partition("clear");
        store.setWithTimeout(type, key(type.cacheName(), "1"), List.of("a"), 300L, TimeUnit.SECONDS);
        assertTrue(Boolean.TRUE.equals(redisTemplate.hasKey(indexKeyOf(type))),
                "索引键应由写入创建");

        store.clearAllStrict();

        List<String> remaining = new ArrayList<>();
        try (var cursor = redisTemplate.scan(ScanOptions.scanOptions()
                .match(PREFIX + "*").count(1_000).build())) {
            while (cursor.hasNext()) {
                remaining.add(new String(cursor.next().getBytes(StandardCharsets.UTF_8)));
            }
        }
        assertTrue(remaining.isEmpty(), "全量清理后不应残留任何键，实际: " + remaining);
    }
}
