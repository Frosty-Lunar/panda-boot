package com.panda.service;

import com.panda.system.application.service.DictDataVersionService;
import com.panda.common.constant.CacheConstant;
import com.panda.framework.cache.CacheProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DictDataVersionServiceTest {

    @Mock
    private RedisConnectionFactory connectionFactory;
    @Mock
    private RedisConnection connection;
    @Mock
    private CacheProperties cacheProperties;

    private DictDataVersionService dictDataVersionService;

    @BeforeEach
    void setUp() {
        when(cacheProperties.getKeyPrefix()).thenReturn("test-app");
        dictDataVersionService = new DictDataVersionService(connectionFactory, cacheProperties);
    }

    @Test
    void currentReturnsZeroWhenTheVersionKeyDoesNotExist() {
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.get(expectedVersionKey())).thenReturn(null);

        assertEquals(0L, dictDataVersionService.current());
    }

    @Test
    void currentReadsTheNumericVersionStoredInRedis() {
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.get(expectedVersionKey())).thenReturn("42".getBytes(StandardCharsets.UTF_8));

        assertEquals(42L, dictDataVersionService.current());
    }

    @Test
    void bumpReturnsTheIncrementedVersion() {
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.incr(expectedVersionKey())).thenReturn(7L);

        assertEquals(7L, dictDataVersionService.bump());
    }

    @Test
    void bumpSwallowsRedisFailuresSoDictWritesNeverFailAfterCommit() {
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.incr(expectedVersionKey())).thenThrow(new IllegalStateException("redis down"));

        assertEquals(0L, dictDataVersionService.bump());
    }

    @Test
    void currentPropagatesRedisFailuresSoClientsCanFallBackToFullFetch() {
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.get(expectedVersionKey())).thenThrow(new IllegalStateException("redis down"));

        assertThrows(IllegalStateException.class, () -> dictDataVersionService.current());
    }

    private byte[] expectedVersionKey() {
        return CacheConstant.buildKeyWithPrefix("test-app", "dict:data:version", "all")
                .getBytes(StandardCharsets.UTF_8);
    }
}
