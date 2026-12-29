package com.panda.framework.cache;

import com.panda.common.constant.CacheConstant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 短生命周期 Redis 状态边界。
 *
 * <p>只承载计数器、索引和集合成员等字符串状态，不承载业务对象或认证会话。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisStateStore {

    private static final String LUA_INCREMENT_WITH_EXPIRE_IF_FIRST =
            "local count = redis.call('incr', KEYS[1]); if count == 1 then redis.call('expire', KEYS[1], ARGV[1]); end; return count";
    private static final RedisScript<Long> INCREMENT_WITH_EXPIRE_IF_FIRST_SCRIPT =
            RedisScript.of(LUA_INCREMENT_WITH_EXPIRE_IF_FIRST, Long.class);

    private final StringRedisTemplate stringRedisTemplate;

    public Long getLong(String key) {
        requireStateKey(key);
        String value = execute(() -> stringRedisTemplate.opsForValue().get(key), null,
                "读取 Redis 状态失败: key={}", key);
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException exception) {
            log.warn("Redis 状态计数格式错误，已移除: key={}", key);
            delete(key);
            return null;
        }
    }

    public long incrementWithExpireIfFirst(String key, Duration timeout) {
        requireStateKey(key);
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("Redis 状态过期时间必须大于 0");
        }
        long timeoutSeconds = Math.max(1L, timeout.toSeconds());
        return execute(() -> {
            Long result = stringRedisTemplate.execute(INCREMENT_WITH_EXPIRE_IF_FIRST_SCRIPT,
                    Collections.singletonList(key), String.valueOf(timeoutSeconds));
            return result != null ? result : 0L;
        }, 0L, "Redis 状态原子递增失败: key={}", key);
    }

    public boolean delete(String key) {
        requireStateKey(key);
        return execute(() -> Boolean.TRUE.equals(stringRedisTemplate.delete(key)), false,
                "删除 Redis 状态失败: key={}", key);
    }

    public boolean exists(String key) {
        requireStateKey(key);
        return execute(() -> Boolean.TRUE.equals(stringRedisTemplate.hasKey(key)), false,
                "检查 Redis 状态失败: key={}", key);
    }

    public long setAdd(String key, String... values) {
        requireStateKey(key);
        return execute(() -> {
            Long result = stringRedisTemplate.opsForSet().add(key, values);
            return result != null ? result : 0L;
        }, 0L, "写入 Redis 状态集合失败: key={}", key);
    }

    public long setRemove(String key, String... values) {
        requireStateKey(key);
        return execute(() -> {
            Long result = stringRedisTemplate.opsForSet().remove(key, (Object[]) values);
            return result != null ? result : 0L;
        }, 0L, "移除 Redis 状态集合成员失败: key={}", key);
    }

    public Set<String> setMembers(String key) {
        requireStateKey(key);
        return execute(() -> {
            Set<String> members = stringRedisTemplate.opsForSet().members(key);
            return members != null ? members : Set.of();
        }, Set.of(), "读取 Redis 状态集合失败: key={}", key);
    }

    private <T> T execute(Supplier<T> action, T fallback, String logMessage, Object... logArgs) {
        try {
            T result = action.get();
            return result != null ? result : fallback;
        } catch (Exception exception) {
            log.error(logMessage, logArgs, exception);
            return fallback;
        }
    }

    private void requireStateKey(String key) {
        String prefix = CacheConstant.statePrefix() + ":";
        if (key == null || key.isBlank() || !key.startsWith(prefix)) {
            throw new IllegalArgumentException("只能操作 Redis 状态键: " + prefix);
        }
    }
}