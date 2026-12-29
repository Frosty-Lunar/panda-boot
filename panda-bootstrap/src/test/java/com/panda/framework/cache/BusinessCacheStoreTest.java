package com.panda.framework.cache;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisKeyCommands;
import org.springframework.data.redis.connection.RedisSetCommands;
import org.springframework.data.redis.connection.RedisStringCommands;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BusinessCacheStoreTest {

    private static final String KEY = "PANDA:CACHE:sample:42";
    private static final BusinessCacheType<List<String>> TYPE = BusinessCacheType.list("sample", String.class);

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private RedisStringCommands stringCommands;
    @Mock
    private RedisSetCommands setCommands;
    @Mock
    private RedisKeyCommands keyCommands;

    private BusinessCacheStore businessCacheStore;

    @BeforeEach
    void setUp() {
        CacheProperties cacheProperties = new CacheProperties();
        businessCacheStore = new BusinessCacheStore(stringRedisTemplate, JsonMapper.builder().build(), cacheProperties);
    }

    /**
     * 写入走 pipeline：把回调收到的连接换成受控 mock，
     * 以便断言 SET / SADD / EXPIRE 都发生在同一次往返里。
     */
    private void mockPipelineConnection() {
        RedisConnection connection = mock(RedisConnection.class);
        when(connection.stringCommands()).thenReturn(stringCommands);
        when(connection.setCommands()).thenReturn(setCommands);
        when(connection.keyCommands()).thenReturn(keyCommands);
        when(stringRedisTemplate.executePipelined(any(RedisCallback.class)))
                .thenAnswer(invocation -> {
                    invocation.getArgument(0, RedisCallback.class).doInRedis(connection);
                    return List.of();
                });
    }

    @Test
    void writesPlainJsonAndRegistersPartitionIndex() {
        mockPipelineConnection();

        businessCacheStore.setWithTimeout(TYPE, KEY, List.of("a", "b"), 60L, TimeUnit.SECONDS);

        ArgumentCaptor<byte[]> payload = ArgumentCaptor.forClass(byte[].class);
        verify(stringCommands).setEx(any(byte[].class), eq(60L), payload.capture());
        assertEquals("[\"a\",\"b\"]", new String(payload.getValue(), StandardCharsets.UTF_8));
        // 写入必须同时登记到分区索引，否则整区失效会漏删该键
        verify(setCommands).sAdd(any(byte[].class), any(byte[].class));
        verify(keyCommands).expire(any(byte[].class), anyLong());
    }

    @Test
    void partitionEvictionNeverFallsBackToGlobalScan() {
        // 空分区直接返回，不扫描整个键空间。
        SetOperations<String, String> sets = mock();
        Cursor<String> cursor = mock();
        when(stringRedisTemplate.opsForSet()).thenReturn(sets);
        when(sets.scan(eq("PANDA:CACHE:__index:sample"), any())).thenReturn(cursor);

        assertEquals(0L, businessCacheStore.deleteByPartitionIndexStrict("sample"));
        verify(stringRedisTemplate, never()).scan(any());
    }

    @Test
    void readsOnlyThroughRegisteredBusinessType() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(KEY)).thenReturn("[\"a\",\"b\"]");

        assertEquals(List.of("a", "b"), businessCacheStore.get(TYPE, KEY));
    }

    @Test
    void removesLegacyTypeTaggedPayloadInsteadOfDeserializingIt() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(KEY)).thenReturn("{\"@class\":\"java.io.File\"}");

        assertNull(businessCacheStore.get(TYPE, KEY));
        verify(stringRedisTemplate).delete(KEY);
    }

    @Test
    void rejectsAuthenticationKeysBeforeAnyRedisAccess() {
        assertThrows(IllegalArgumentException.class,
                () -> businessCacheStore.get(TYPE, "sa-token:login:42"));

        verify(stringRedisTemplate, never()).opsForValue();
        verify(stringRedisTemplate, never()).delete(anyString());
    }

    @Test
    void rejectsMismatchedTypeContractBeforeAnyRedisAccess() {
        BusinessCacheType<String> otherType = BusinessCacheType.value("other", String.class);

        assertThrows(IllegalArgumentException.class, () -> businessCacheStore.get(otherType, KEY));
        verify(stringRedisTemplate, never()).opsForValue();
    }
}
