package com.panda.system.application.service.auth;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import com.panda.common.constant.CacheConstant;
import com.panda.framework.cache.RedisStateStore;
import com.panda.common.util.ThrowUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Locale;

/**
 * 登录失败次数守卫。
 *
 * <p>失败计数按“登录标识 + 客户端 IP”组合限流，避免第三方仅知道账号便可锁定该账号；
 * Redis 键只保存组合标识的 SHA-256 摘要，避免在缓存键中暴露用户名或邮箱。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginFailGuard {

    private static final String UNKNOWN_CLIENT_IP = "unknown";

    private final RedisStateStore redisStateStore;

    public void checkLimit(String cachePrefix, String loginIdentifier, String clientIp) {
        String key = buildKey(cachePrefix, loginIdentifier, clientIp);
        Long failCount = redisStateStore.getLong(key);
        if (failCount != null && failCount >= CacheConstant.LOGIN_FAIL_MAX_COUNT) {
            log.warn("登录失败次数过多: loginKey={}, failCount={}", key, failCount);
            ThrowUtil.throwException("登录失败次数过多，请 " + (CacheConstant.LOGIN_FAIL_LOCK_SECONDS / 60) + " 分钟后再试");
        }
    }

    public void increment(String cachePrefix, String loginIdentifier, String clientIp) {
        String key = buildKey(cachePrefix, loginIdentifier, clientIp);
        long failCount = redisStateStore.incrementWithExpireIfFirst(key,
                Duration.ofSeconds(CacheConstant.LOGIN_FAIL_LOCK_SECONDS));
        log.debug("登录失败计数: loginKey={}, failCount={}", key, failCount);
    }

    public void clear(String cachePrefix, String loginIdentifier, String clientIp) {
        String key = buildKey(cachePrefix, loginIdentifier, clientIp);
        redisStateStore.delete(key);
        log.debug("清除登录失败计数: loginKey={}", key);
    }

    private String buildKey(String cachePrefix, String loginIdentifier, String clientIp) {
        String normalizedIdentifier = StrUtil.trimToEmpty(loginIdentifier).toLowerCase(Locale.ROOT);
        String normalizedClientIp = StrUtil.trimToNull(clientIp);
        String attemptIdentity = normalizedIdentifier + '\0'
                + (normalizedClientIp == null ? UNKNOWN_CLIENT_IP : normalizedClientIp);
        return CacheConstant.buildLoginFailStateKey(cachePrefix, SecureUtil.sha256(attemptIdentity));
    }
}
