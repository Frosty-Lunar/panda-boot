package com.panda.framework.cache;

import com.panda.framework.cache.RedisStateStore;
import com.panda.common.constant.CacheConstant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisStateStoreTest {

    private static final String KEY = CacheConstant.statePrefix() + ":admin:login:fail:abc";

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private RedisStateStore redisStateStore;

    @BeforeEach
    void setUp() {
        redisStateStore = new RedisStateStore(stringRedisTemplate);
    }

    @Test
    void incrementsStateWithAtomicExpiryScript() {
        when(stringRedisTemplate.execute(any(), eq(List.of(KEY)), eq("60"))).thenReturn(1L);

        assertEquals(1L, redisStateStore.incrementWithExpireIfFirst(KEY, Duration.ofMinutes(1)));
        verify(stringRedisTemplate).execute(any(), eq(List.of(KEY)), eq("60"));
        verify(valueOperations, never()).increment(KEY, 1L);
    }

    @Test
    void loginFailStateKeysAreEncodedPerScope() {
        String firstScope = "admin:租户/A";
        String secondScope = "admin";
        String fingerprint = "a".repeat(64);
        String firstKey = CacheConstant.buildLoginFailStateKey(firstScope, fingerprint);
        String secondKey = CacheConstant.buildLoginFailStateKey(secondScope, fingerprint);

        assertNotEquals(firstKey, secondKey);
        assertFalse(firstKey.contains(firstScope));
        assertTrue(firstKey.startsWith(CacheConstant.statePrefix() + ":login:fail:"));
    }

    @Test
    void rejectsNonSha256LoginFailFingerprints() {
        assertThrows(IllegalArgumentException.class,
                () -> CacheConstant.buildLoginFailStateKey("admin", "not-a-sha256-fingerprint"));
    }

    @Test
    void rejectsBusinessCacheKeysBeforeRedisAccess() {
        assertThrows(IllegalArgumentException.class,
                () -> redisStateStore.incrementWithExpireIfFirst("PANDA:CACHE:user:1", Duration.ofSeconds(1)));
        verify(stringRedisTemplate, never()).execute(any(), any(), any());
    }
}