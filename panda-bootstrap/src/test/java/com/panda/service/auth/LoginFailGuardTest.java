package com.panda.service.auth;

import com.panda.system.application.service.auth.LoginFailGuard;
import com.panda.common.constant.CacheConstant;
import com.panda.framework.cache.RedisStateStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginFailGuardTest {

    @Mock
    private RedisStateStore redisStateStore;

    @Test
    void usesCaseInsensitiveHashedKeyForSameLoginAttemptIdentity() {
        when(redisStateStore.getLong(anyString())).thenReturn(null);
        LoginFailGuard guard = new LoginFailGuard(redisStateStore);

        guard.checkLimit(CacheConstant.SYSTEM_LOGIN_FAIL_COUNT, "Admin_User", "203.0.113.7");
        guard.checkLimit(CacheConstant.SYSTEM_LOGIN_FAIL_COUNT, " admin_user ", "203.0.113.7");

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(redisStateStore, times(2)).getLong(keyCaptor.capture());
        List<String> keys = keyCaptor.getAllValues();
        String expectedPrefix = CacheConstant.statePrefix() + ":login:fail:";
        assertEquals(keys.getFirst(), keys.getLast());
        assertEquals(expectedPrefix, keys.getFirst().substring(0, expectedPrefix.length()));
        assertTrue(keys.getFirst().substring(expectedPrefix.length()).contains(":"));
        assertFalse(keys.getFirst().contains("Admin_User"));
        assertFalse(keys.getFirst().contains("203.0.113.7"));
    }

    @Test
    void separatesFailureCountersByClientIp() {
        when(redisStateStore.getLong(anyString())).thenReturn(null);
        LoginFailGuard guard = new LoginFailGuard(redisStateStore);

        guard.checkLimit(CacheConstant.SYSTEM_LOGIN_FAIL_COUNT, "user@example.test", "203.0.113.7");
        guard.checkLimit(CacheConstant.SYSTEM_LOGIN_FAIL_COUNT, "user@example.test", "203.0.113.8");

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(redisStateStore, times(2)).getLong(keyCaptor.capture());
        List<String> keys = keyCaptor.getAllValues();
        assertNotEquals(keys.getFirst(), keys.getLast());
    }
}