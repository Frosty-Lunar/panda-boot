package com.panda.service;

import com.panda.system.application.service.SystemCacheService;
import com.panda.framework.cache.BusinessCacheStore;
import com.panda.framework.cache.BusinessCacheType;
import com.panda.framework.cache.CacheProperties;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import com.panda.common.namespace.ProductNamespace;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemCacheServiceTest {

    private static final String CACHE_NAME = "system:test";
    private static final String OTHER_CACHE_NAME = "system:other";
    private static final String KEY = "42";
    private static final long TTL_SECONDS = 120L;
    private static final String FULL_KEY = "PANDA:CACHE:system:test:42";
    private static final BusinessCacheType<String> CACHE_TYPE = BusinessCacheType.value(CACHE_NAME, String.class);
    private static final BusinessCacheType<String> OTHER_CACHE_TYPE = BusinessCacheType.value(OTHER_CACHE_NAME, String.class);

    @Mock
    private BusinessCacheStore businessCacheStore;
    private final CacheProperties cacheProperties = new CacheProperties();

    private SystemCacheService newService() {
        return new SystemCacheService(businessCacheStore, cacheProperties, null,
                tools.jackson.databind.json.JsonMapper.builder().build());
    }

    @Test
    void getOrLoadReturnsCachedValueWithoutCallingLoaderWhenRedisHits() {
        SystemCacheService systemCacheService = newService();
        AtomicInteger loaderCalls = new AtomicInteger();
        when(businessCacheStore.get(CACHE_TYPE, FULL_KEY)).thenReturn("redis-value");

        String result = systemCacheService.getOrLoad(CACHE_TYPE, KEY, () -> {
            loaderCalls.incrementAndGet();
            return "loader-value";
        }, TTL_SECONDS);

        assertEquals("redis-value", result);
        assertEquals(0, loaderCalls.get());
        verify(businessCacheStore, never()).putIfCurrent(any(), anyString(), anyString(), anyLong(), anyString());
    }

    @Test
    void getOrLoadCallsLoaderAndWritesRedisWithPositiveTtlJitterWhenRedisMisses() {
        when(businessCacheStore.loadGeneration()).thenReturn("generation");
        SystemCacheService systemCacheService = newService();
        AtomicInteger loaderCalls = new AtomicInteger();
        when(businessCacheStore.get(CACHE_TYPE, FULL_KEY)).thenReturn(null);

        String result = systemCacheService.getOrLoad(CACHE_TYPE, KEY, () -> {
            loaderCalls.incrementAndGet();
            return "loaded-value";
        }, TTL_SECONDS);

        assertEquals("loaded-value", result);
        assertEquals(1, loaderCalls.get());

        ArgumentCaptor<Long> ttlCaptor = ArgumentCaptor.forClass(Long.class);
        verify(businessCacheStore).putIfCurrent(eq(CACHE_TYPE), eq(FULL_KEY), eq("loaded-value"),
                ttlCaptor.capture(), eq("generation"));
        long ttlWithJitter = ttlCaptor.getValue();
        assertTrue(ttlWithJitter >= TTL_SECONDS);
        assertTrue(ttlWithJitter <= TTL_SECONDS + TTL_SECONDS / 20L);
    }

    @Test
    void getOrLoadReturnsLocalValueWithoutTouchingRedisOnSecondRead() {
        SystemCacheService systemCacheService = newService();
        when(businessCacheStore.get(CACHE_TYPE, FULL_KEY)).thenReturn("redis-value");

        String first = systemCacheService.getOrLoad(CACHE_TYPE, KEY, () -> "loader-value", TTL_SECONDS);
        String second = systemCacheService.getOrLoad(CACHE_TYPE, KEY, () -> "loader-value", TTL_SECONDS);

        assertEquals("redis-value", first);
        assertEquals("redis-value", second);
        verify(businessCacheStore).get(CACHE_TYPE, FULL_KEY);
    }

    @Test
    void remoteInvalidationMessageEvictsLocalValue() {
        SystemCacheService systemCacheService = newService();
        when(businessCacheStore.get(CACHE_TYPE, FULL_KEY)).thenReturn("redis-value", "redis-new-value");

        String first = systemCacheService.getOrLoad(CACHE_TYPE, KEY, () -> "loader-value", TTL_SECONDS);
        systemCacheService.handleInvalidationMessage("KEY\t" + CACHE_NAME + "\t" + FULL_KEY);
        String second = systemCacheService.getOrLoad(CACHE_TYPE, KEY, () -> "loader-value", TTL_SECONDS);

        assertEquals("redis-value", first);
        assertEquals("redis-new-value", second);
        verify(businessCacheStore, times(2)).get(CACHE_TYPE, FULL_KEY);
    }

    @Test
    void getOrLoadDoesNotWriteRedisWhenLoaderReturnsNull() {
        SystemCacheService systemCacheService = newService();
        when(businessCacheStore.get(CACHE_TYPE, FULL_KEY)).thenReturn(null);

        String result = systemCacheService.getOrLoad(CACHE_TYPE, KEY, () -> null, TTL_SECONDS);

        assertNull(result);
        verify(businessCacheStore, never()).putIfCurrent(any(), anyString(), any(), anyLong(), anyString());
    }

    @Test
    void getOrLoadChecksRedisAgainUnderKeyLockBeforeLoading() {
        SystemCacheService systemCacheService = newService();
        AtomicInteger loaderCalls = new AtomicInteger();
        when(businessCacheStore.get(CACHE_TYPE, FULL_KEY)).thenReturn(null, "redis-new-value");

        String result = systemCacheService.getOrLoad(CACHE_TYPE, KEY, () -> {
            loaderCalls.incrementAndGet();
            return "should-not-load";
        }, TTL_SECONDS);

        assertEquals("redis-new-value", result);
        assertEquals(0, loaderCalls.get());
        verify(businessCacheStore, never()).putIfCurrent(any(), anyString(), any(), anyLong(), anyString());
    }

    @Test
    void getOrLoadEvictsStructurallyInvalidRedisValueAndReloadsSource() {
        when(businessCacheStore.loadGeneration()).thenReturn("generation");
        BusinessCacheType<List<CacheEntry>> entryCacheType = BusinessCacheType.list("system:dict-test", CacheEntry.class);
        String fullKey = "PANDA:CACHE:system:dict-test:42";
        SystemCacheService systemCacheService = newService();
        List<CacheEntry> staleValue = List.of(new CacheEntry(null, "0"));
        List<CacheEntry> sourceValue = List.of(new CacheEntry(1L, "0"));
        when(businessCacheStore.get(entryCacheType, fullKey)).thenReturn(staleValue, null);

        List<CacheEntry> result = systemCacheService.getOrLoad(
                entryCacheType, KEY, () -> sourceValue, TTL_SECONDS,
                entries -> entries.stream().allMatch(entry -> entry.id() != null && entry.value() != null)
        );

        assertEquals(sourceValue, result);
        InOrder inOrder = inOrder(businessCacheStore);
        inOrder.verify(businessCacheStore).get(entryCacheType, fullKey);
        inOrder.verify(businessCacheStore).deleteStrict(fullKey);
        inOrder.verify(businessCacheStore).get(entryCacheType, fullKey);
        inOrder.verify(businessCacheStore).putIfCurrent(eq(entryCacheType), eq(fullKey), eq(sourceValue),
                anyLong(), eq("generation"));
    }

    @Test
    void evictEvictAllAndClearAllDelegateToStrictBusinessCacheDeletion() {
        SystemCacheService systemCacheService = newService();

        systemCacheService.evict(CACHE_TYPE, KEY);
        systemCacheService.evictAll(CACHE_TYPE, OTHER_CACHE_TYPE);
        systemCacheService.clearAll();

        InOrder inOrder = inOrder(businessCacheStore);
        inOrder.verify(businessCacheStore).deleteStrict(FULL_KEY);
        inOrder.verify(businessCacheStore).deleteByPartitionIndexStrict(CACHE_NAME);
        inOrder.verify(businessCacheStore).deleteByPartitionIndexStrict(OTHER_CACHE_NAME);
        inOrder.verify(businessCacheStore).clearAllStrict();
    }

    @Test
    void evictPropagatesStrictDeleteFailure() {
        SystemCacheService systemCacheService = newService();
        RuntimeException redisFailure = new RuntimeException("redis down");
        when(businessCacheStore.deleteStrict(FULL_KEY)).thenThrow(redisFailure);

        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> systemCacheService.evict(CACHE_TYPE, KEY));

        assertEquals(redisFailure, thrown);
    }

    @Test
    void getOrLoadUsesNamespaceDerivedCachePrefix() {
        ProductNamespace.applyConfigured("custom");
        try {
            SystemCacheService systemCacheService = newService();
            String customFullKey = "CUSTOM:CACHE:system:test:42";
            when(businessCacheStore.get(CACHE_TYPE, customFullKey)).thenReturn("redis-value");

            String result = systemCacheService.getOrLoad(CACHE_TYPE, KEY, () -> "loader-value", TTL_SECONDS);

            assertEquals("redis-value", result);
            verify(businessCacheStore).get(CACHE_TYPE, customFullKey);
        } finally {
            ProductNamespace.applyConfigured(ProductNamespace.DEFAULT);
        }
    }

    @Test
    void invalidationBetweenRedisReadAndLocalFillPreventsStalePromotion() {
        SystemCacheService service = newService();
        when(businessCacheStore.get(CACHE_TYPE, FULL_KEY)).thenAnswer(invocation -> {
            service.handleInvalidationMessage("KEY\t" + CACHE_NAME + "\t" + FULL_KEY);
            return "old";
        }).thenReturn("new");

        assertEquals("old", service.getOrLoad(CACHE_TYPE, KEY, () -> "unused"));
        assertEquals("new", service.getOrLoad(CACHE_TYPE, KEY, () -> "unused"));
    }

    @Test
    void rejectedRedisFillDoesNotPopulateLocalCache() {
        SystemCacheService service = newService();
        when(businessCacheStore.loadGeneration()).thenReturn("old-generation");
        assertEquals("old", service.getOrLoad(CACHE_TYPE, KEY, () -> {
            service.evict(CACHE_TYPE, KEY);
            return "old";
        }));
        verify(businessCacheStore).putIfCurrent(eq(CACHE_TYPE), eq(FULL_KEY), eq("old"), anyLong(), eq("old-generation"));
        assertEquals("new", service.getOrLoad(CACHE_TYPE, KEY, () -> "new"));
    }

    @Test
    void transactionalMissDoesNotPublishItsDatabaseSnapshot() {
        SystemCacheService service = newService();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertEquals("snapshot", service.getOrLoad(CACHE_TYPE, KEY, () -> "snapshot"));
        } finally {
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
        verify(businessCacheStore, never()).loadGeneration();
        assertEquals("committed", service.getOrLoad(CACHE_TYPE, KEY, () -> "committed"));
    }

    private record CacheEntry(Long id, String value) {
    }
}
