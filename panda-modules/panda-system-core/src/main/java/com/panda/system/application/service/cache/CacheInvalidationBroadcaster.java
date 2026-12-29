package com.panda.system.application.service.cache;

import com.panda.common.constant.CacheConstant;
import com.panda.framework.cache.CacheProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import java.nio.charset.StandardCharsets;

/**
 * 跨实例 L1 失效广播：通道名与发布端（消费端解析在 {@code SystemCacheService}）。
 *
 * <p>通道名按产品命名空间派生，必须在调用时计算——Bean 创建期捕获默认前缀会与
 * 装载后的命名空间分叉。广播失败只记日志：失效兜底依赖 TTL 与读路径契约校验。</p>
 */
@Slf4j
public class CacheInvalidationBroadcaster {

    private final CacheProperties cacheProperties;
    private final RedisConnectionFactory connectionFactory;

    public CacheInvalidationBroadcaster(CacheProperties cacheProperties, RedisConnectionFactory connectionFactory) {
        this.cacheProperties = cacheProperties;
        this.connectionFactory = connectionFactory;
    }

    public String channel() {
        return CacheConstant.buildKeyWithPrefix(cacheProperties.getKeyPrefix(), "local:invalidation");
    }

    public void publishKey(String cacheName, String fullKey) {
        publish("KEY\t" + cacheName + "\t" + fullKey);
    }

    public void publishPartition(String cacheName) {
        publish("CACHE\t" + cacheName);
    }

    public void publishAll() {
        publish("ALL");
    }

    private void publish(String payload) {
        try {
            if (connectionFactory == null) {
                return;
            }
            try (RedisConnection connection = connectionFactory.getConnection()) {
                connection.publish(
                        channel().getBytes(StandardCharsets.UTF_8),
                        payload.getBytes(StandardCharsets.UTF_8)
                );
            }
        } catch (Exception e) {
            log.warn("广播本地缓存失效失败: {}", payload, e);
        }
    }
}
