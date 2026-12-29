package com.panda.framework.cache;

import tools.jackson.databind.JavaType;
import tools.jackson.databind.ObjectMapper;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * 一个业务缓存分区的值类型契约与本地缓存策略。
 *
 * <p>类型由代码在读取前确定，而不是写入 Redis 的 Java 类名。</p>
 *
 * <p>{@code localTtlSeconds} 控制该分区在 L1（进程内 Caffeine）的存活时间。
 * 这个值不决定数据新鲜度上限——新鲜度由写路径的精准失效与跨实例广播保证；
 * 它只是「广播不可达时的最长陈旧窗口」。因此静态分区可以放宽，
 * 权限、用户偏好等会随操作立即变化的分区必须收紧。</p>
 */
public final class BusinessCacheType<T> {

    /**
     * 未显式声明时沿用全局 {@code panda.cache.local-ttl-seconds}。
     * 用 0 表示「不覆盖」，而不是引入 null 语义。
     */
    public static final long INHERIT_LOCAL_TTL = 0L;

    /**
     * 已声明过的分区名。
     *
     * <p>分区名可以含冒号（如 {@code dict:item:all-enabled}），从完整缓存键反解分区名
     * 时必须按最长已知分区名匹配。所有分区都经由本类工厂创建，因此这里在构造时
     * 自动登记，无需上层的注册表反向注入到 infrastructure。</p>
     */
    private static final Set<String> REGISTERED_CACHE_NAMES = ConcurrentHashMap.newKeySet();

    /**
     * 已知分区名的快照，供按最长前缀匹配解析缓存键所属分区。
     */
    public static Set<String> registeredCacheNames() {
        return Set.copyOf(REGISTERED_CACHE_NAMES);
    }

    private final String cacheName;
    private final Function<ObjectMapper, JavaType> typeResolver;
    private final long localTtlSeconds;

    private BusinessCacheType(String cacheName, Function<ObjectMapper, JavaType> typeResolver,
                              long localTtlSeconds) {
        if (cacheName == null || cacheName.isBlank()) {
            throw new IllegalArgumentException("业务缓存名称不能为空");
        }
        if (localTtlSeconds < 0) {
            throw new IllegalArgumentException("本地缓存过期时间不能为负数");
        }
        this.cacheName = cacheName;
        this.typeResolver = Objects.requireNonNull(typeResolver, "typeResolver");
        this.localTtlSeconds = localTtlSeconds;
        REGISTERED_CACHE_NAMES.add(cacheName);
    }

    public static <T> BusinessCacheType<T> value(String cacheName, Class<T> valueType) {
        return value(cacheName, valueType, INHERIT_LOCAL_TTL);
    }

    /**
     * 声明分区专属的 L1 存活时间（秒）。
     *
     * <p>只影响进程内 Caffeine，不改变 Redis 侧 TTL。</p>
     */
    public static <T> BusinessCacheType<T> value(String cacheName, Class<T> valueType,
                                                 long localTtlSeconds) {
        Objects.requireNonNull(valueType, "valueType");
        return new BusinessCacheType<>(cacheName, mapper -> mapper.constructType(valueType),
                localTtlSeconds);
    }

    public static <E> BusinessCacheType<List<E>> list(String cacheName, Class<E> elementType) {
        return list(cacheName, elementType, INHERIT_LOCAL_TTL);
    }

    public static <E> BusinessCacheType<List<E>> list(String cacheName, Class<E> elementType,
                                                      long localTtlSeconds) {
        return collection(cacheName, List.class, elementType, localTtlSeconds);
    }

    public static <E> BusinessCacheType<Set<E>> set(String cacheName, Class<E> elementType) {
        return set(cacheName, elementType, INHERIT_LOCAL_TTL);
    }

    public static <E> BusinessCacheType<Set<E>> set(String cacheName, Class<E> elementType,
                                                    long localTtlSeconds) {
        return collection(cacheName, Set.class, elementType, localTtlSeconds);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <C extends Collection<E>, E> BusinessCacheType<C> collection(
            String cacheName, Class<? extends Collection> collectionType, Class<E> elementType,
            long localTtlSeconds
    ) {
        Objects.requireNonNull(elementType, "elementType");
        return new BusinessCacheType<>(cacheName,
                mapper -> mapper.getTypeFactory().constructCollectionType(collectionType, elementType),
                localTtlSeconds);
    }

    public String cacheName() {
        return cacheName;
    }

    /**
     * 该分区的 L1 存活时间；返回 {@link #INHERIT_LOCAL_TTL} 表示沿用全局配置。
     */
    public long localTtlSeconds() {
        return localTtlSeconds;
    }

    public JavaType resolve(ObjectMapper objectMapper) {
        return typeResolver.apply(objectMapper);
    }
}
