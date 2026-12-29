package com.panda.service.monitor.impl;

import com.panda.system.application.service.monitor.impl.CacheMonitorServiceImpl;
import com.panda.common.exception.BusinessException;
import com.panda.framework.cache.BusinessCacheStore;
import com.panda.framework.cache.CacheProperties;
import com.panda.system.api.cache.SystemCacheManagementApi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.DataType;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import com.panda.common.namespace.ProductNamespace;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CacheMonitorServiceImplTest {

    @Mock
    private BusinessCacheStore businessCacheStore;
    @Mock
    private SystemCacheManagementApi systemCacheService;
    @Mock
    private RedisConnectionFactory connectionFactory;
    @Mock
    private RedisConnection redisConnection;
    private final CacheProperties cacheProperties = new CacheProperties();

    private CacheMonitorServiceImpl newService() {
        return new CacheMonitorServiceImpl(connectionFactory, businessCacheStore, cacheProperties, systemCacheService);
    }

    @Test
    void clearByPatternDeletesOnlyCompletedBusinessCacheScanResults() {
        CacheMonitorServiceImpl cacheMonitorService = newService();
        Set<String> keys = Set.of("PANDA:CACHE:system:test:1", "PANDA:CACHE:system:test:2");
        BusinessCacheStore.ScanResult scanResult = new BusinessCacheStore.ScanResult(keys, 2L, 1000, true, 4L, false);
        when(businessCacheStore.scanKeysBounded("PANDA:CACHE:system:test:*", 1000, 500L)).thenReturn(scanResult);
        when(systemCacheService.deleteKeys(anyCollection())).thenReturn(2L);

        long deletedCount = cacheMonitorService.clearByPattern("system:test:*");

        assertEquals(2L, deletedCount);
        verify(businessCacheStore).scanKeysBounded("PANDA:CACHE:system:test:*", 1000, 500L);
        verify(systemCacheService).deleteKeys(anyCollection());
    }

    @Test
    void clearByPatternRejectsIncompleteScanWithoutDeleting() {
        CacheMonitorServiceImpl cacheMonitorService = newService();
        BusinessCacheStore.ScanResult scanResult = new BusinessCacheStore.ScanResult(
                Set.of("PANDA:CACHE:system:test:1"), 1000L, 1000, false, 4L, false);
        when(businessCacheStore.scanKeysBounded("PANDA:CACHE:system:test:*", 1000, 500L)).thenReturn(scanResult);

        assertThrows(BusinessException.class, () -> cacheMonitorService.clearByPattern("system:test:*"));
        verify(systemCacheService, never()).deleteKeys(anyCollection());
    }

    @Test
    void clearByPatternUsesNamespaceDerivedBusinessCachePrefix() {
        ProductNamespace.applyConfigured("custom");
        try {
            CacheMonitorServiceImpl cacheMonitorService = newService();
            BusinessCacheStore.ScanResult scanResult = new BusinessCacheStore.ScanResult(
                    Set.of("CUSTOM:CACHE:system:test:1"), 1L, 1000, true, 1L, false);
            when(businessCacheStore.scanKeysBounded("CUSTOM:CACHE:system:test:*", 1000, 500L)).thenReturn(scanResult);
            when(systemCacheService.deleteKeys(anyCollection())).thenReturn(1L);

            assertEquals(1L, cacheMonitorService.clearByPattern("system:test:*"));
            verify(businessCacheStore).scanKeysBounded("CUSTOM:CACHE:system:test:*", 1000, 500L);
        } finally {
            ProductNamespace.applyConfigured(ProductNamespace.DEFAULT);
        }
    }

    @Test
    void getKeysByPatternScopesPatternToBusinessCacheAndUsesValidatedLimit() {
        CacheMonitorServiceImpl cacheMonitorService = newService();
        BusinessCacheStore.ScanResult sample = new BusinessCacheStore.ScanResult(
                Set.of("PANDA:CACHE:system:test:1"), 1L, 1000, true, 4L, false);
        when(businessCacheStore.scanKeysBounded("PANDA:CACHE:system:test:*", 1000, 500L)).thenReturn(sample);

        Map<String, Object> result = cacheMonitorService.getKeysByPattern("system:test:*", 1000);

        assertEquals("PANDA:CACHE:system:test:*", result.get("pattern"));
        assertEquals(1000, result.get("limit"));
        assertEquals(1L, result.get("sampledKeyCount"));
        assertFalse(result.containsKey("total"));
        assertTrue(((List<?>) result.get("keys")).contains("PANDA:CACHE:system:test:1"));
        Map<?, ?> sampling = (Map<?, ?>) result.get("sampling");
        assertEquals(1000, sampling.get("scanLimit"));
        assertFalse((Boolean) sampling.get("sampled"));
        verify(businessCacheStore).scanKeysBounded("PANDA:CACHE:system:test:*", 1000, 500L);
    }

    @Test
    void getKeysByPatternRejectsOutOfRangeLimitBeforeScanning() {
        CacheMonitorServiceImpl cacheMonitorService = newService();

        assertThrows(BusinessException.class, () -> cacheMonitorService.getKeysByPattern("system:test:*", 1001));
        verify(businessCacheStore, never()).scanKeysBounded(anyString(), anyInt(), anyLong());
    }

    @Test
    void deleteKeysDelegatesValidatedBusinessKeys() {
        CacheMonitorServiceImpl cacheMonitorService = newService();
        List<String> keys = List.of("PANDA:CACHE:system:test:1", "PANDA:CACHE:system:test:2");
        when(systemCacheService.deleteKeys(anyCollection())).thenReturn(2L);

        long deletedCount = cacheMonitorService.deleteKeys(keys);

        assertEquals(2L, deletedCount);
        verify(systemCacheService).deleteKeys(anyCollection());
    }

    @Test
    void deleteKeysRejectsAuthenticationKeysWithoutTouchingCacheService() {
        CacheMonitorServiceImpl cacheMonitorService = newService();

        assertThrows(BusinessException.class, () -> cacheMonitorService.deleteKeys(List.of("sa-token:login:1")));
        verify(systemCacheService, never()).deleteKeys(anyCollection());
    }

    @Test
    void clearCacheDelegatesNormalizedCacheNameToManagementApi() {
        CacheMonitorServiceImpl cacheMonitorService = newService();

        cacheMonitorService.clearCache(" PANDA:CACHE:system:test ");

        verify(systemCacheService).evictAll("system:test");
        verifyNoInteractions(businessCacheStore);
    }

    @Test
    void clearAllCacheDelegatesToManagementApi() {
        newService().clearAllCache();

        verify(systemCacheService).clearAll();
        verifyNoInteractions(businessCacheStore);
    }

    @Test
    void clearCacheRejectsRedisGlobMetaCharactersWithoutTouchingCacheService() {
        CacheMonitorServiceImpl cacheMonitorService = newService();

        for (String cacheName : List.of("system:*", "system:?", "system:[ab]", "system\\name")) {
            assertThrows(RuntimeException.class, () -> cacheMonitorService.clearCache(cacheName));
        }
        verify(systemCacheService, never()).evictAll(anyString());
    }

    @Test
    void getCacheStatsSamplesOnlyBusinessCacheKeys() {
        CacheMonitorServiceImpl cacheMonitorService = newService();
        BusinessCacheStore.ScanResult sample = new BusinessCacheStore.ScanResult(
                Set.of("PANDA:CACHE:user:1", "PANDA:CACHE:menu:2"), 2L, 1000, false, 8L, false);
        when(businessCacheStore.scanKeysBounded("PANDA:CACHE:*", 1000, 500L)).thenReturn(sample);
        Map<String, Object> localStats = Map.of("localEnabled", true, "redisHitTotal", 7L);
        when(systemCacheService.getLocalCacheStats()).thenReturn(localStats);

        Map<String, Object> result = cacheMonitorService.getCacheStats();

        assertEquals(localStats, result.get("localCacheStats"));
        verify(systemCacheService).getLocalCacheStats();

        assertEquals(2L, result.get("sampledKeyCount"));
        assertEquals(2L, result.get("sampledPandaKeyCount"));
        assertEquals(0L, result.get("sampledOtherKeyCount"));
        assertFalse(result.containsKey("totalCacheKeys"));
        Map<?, ?> sampling = (Map<?, ?>) result.get("sampling");
        assertTrue((Boolean) sampling.get("sampled"));
        assertEquals("扫描达到键数上限", sampling.get("reason"));
        verify(businessCacheStore).scanKeysBounded("PANDA:CACHE:*", 1000, 500L);
    }

    @Test
    void getCacheStatsDegradesOnlySamplingCapabilityWhenBusinessScanFails() {
        CacheMonitorServiceImpl cacheMonitorService = newService();
        when(businessCacheStore.scanKeysBounded("PANDA:CACHE:*", 1000, 500L))
                .thenThrow(new IllegalStateException("scan unavailable"));

        Map<String, Object> result = cacheMonitorService.getCacheStats();

        assertTrue(result.containsKey("sampledKeyCount"));
        Map<?, ?> sampling = (Map<?, ?>) result.get("sampling");
        assertEquals("Redis SCAN 不可用或无权限", sampling.get("reason"));
        Map<?, ?> capabilities = (Map<?, ?>) result.get("capabilities");
        Map<?, ?> scanCapability = (Map<?, ?>) capabilities.get("scanAvailable");
        assertFalse((Boolean) scanCapability.get("supported"));
    }

    @Test
    void getKeyDetailUsesMetadataWithoutReadingBusinessPayload() {
        CacheMonitorServiceImpl cacheMonitorService = newService();
        String key = "PANDA:CACHE:user:1";
        BusinessCacheStore.KeyMetadata metadata = new BusinessCacheStore.KeyMetadata(
                DataType.STRING, 60L, 128L, true, null);
        when(businessCacheStore.getKeyMetadata(key)).thenReturn(metadata);

        Map<String, Object> detail = cacheMonitorService.getKeyDetail(key);

        assertEquals(key, detail.get("key"));
        assertEquals("string", detail.get("type"));
        assertEquals(60L, detail.get("ttl"));
        assertEquals(128L, detail.get("memoryUsage"));
        assertEquals(true, detail.get("memoryUsageAvailable"));
        assertFalse(detail.containsKey("value"));
        verify(businessCacheStore).getKeyMetadata(key);
    }

    @Test
    void getCacheStatsMarksMemoryUsageAvailableWhenBusinessMetadataProbeSucceeds() {
        CacheMonitorServiceImpl cacheMonitorService = newService();
        BusinessCacheStore.ScanResult sample = new BusinessCacheStore.ScanResult(
                Set.of("PANDA:CACHE:user:1"), 1L, 1000, true, 3L, false);
        Properties memoryInfo = new Properties();
        when(businessCacheStore.scanKeysBounded("PANDA:CACHE:*", 1000, 500L)).thenReturn(sample);
        when(businessCacheStore.getKeyMetadata("PANDA:CACHE:user:1")).thenReturn(
                new BusinessCacheStore.KeyMetadata(DataType.STRING, 60L, 256L, true, null));
        when(connectionFactory.getConnection()).thenReturn(redisConnection);
        when(redisConnection.info("memory")).thenReturn(memoryInfo);

        Map<String, Object> stats = cacheMonitorService.getCacheStats();

        @SuppressWarnings("unchecked")
        Map<String, Object> capabilities = (Map<String, Object>) stats.get("capabilities");
        @SuppressWarnings("unchecked")
        Map<String, Object> memoryUsageAvailable = (Map<String, Object>) capabilities.get("memoryUsageAvailable");
        assertEquals(true, memoryUsageAvailable.get("supported"));
        @SuppressWarnings("unchecked")
        Map<String, Object> memoryStats = (Map<String, Object>) stats.get("memoryStats");
        assertEquals(256L, memoryStats.get("sampledKeyMemory"));
    }
}
