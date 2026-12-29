package com.panda.system.application.service;

import com.panda.common.constant.CacheConstant;
import com.panda.framework.cache.CacheProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

/**
 * 字典数据版本号。
 *
 * <p>客户端用它判断本地字典缓存是否仍然新鲜：版本一致则跳过全量拉取。
 * 版本号只需保证“数据变了版本必然变化”，不要求连续递增，因此 INCR 的原子性已足够，
 * 无需为并发变更维护精确计数。</p>
 *
 * <p>读不到 key 按 0 处理：Redis 清空或过期后客户端会因版本不一致触发一次全量拉取，
 * 失效方向是安全的（多拉一次，不会滞留旧数据）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DictDataVersionService {

    private static final String CACHE_NAME = "dict:data:version";

    private final RedisConnectionFactory connectionFactory;
    private final CacheProperties cacheProperties;

    /**
     * 读取当前字典数据版本号。
     */
    public long current() {
        try (RedisConnection connection = connectionFactory.getConnection()) {
            byte[] payload = connection.get(versionKey());
            return payload == null ? 0L : Long.parseLong(new String(payload, StandardCharsets.UTF_8));
        }
    }

    /**
     * 递增字典数据版本号，标记“客户端可见的字典数据已发生变化”。
     *
     * <p>尽力而为：递增失败只记日志不上抛，避免字典写操作在事务提交后因版本记录失败而报错。
     * 失败的后果是客户端多等一次 TTL 或下一次变更才刷新。</p>
     */
    public long bump() {
        try (RedisConnection connection = connectionFactory.getConnection()) {
            Long next = connection.incr(versionKey());
            return next == null ? 0L : next;
        } catch (Exception exception) {
            log.warn("递增字典数据版本号失败，客户端将退回 TTL 刷新策略", exception);
            return 0L;
        }
    }

    private byte[] versionKey() {
        return CacheConstant.buildKeyWithPrefix(cacheProperties.getKeyPrefix(), CACHE_NAME, CacheConstant.CACHE_KEY_ALL)
                .getBytes(StandardCharsets.UTF_8);
    }
}
