package com.panda.service.impl;

import com.panda.file.application.service.impl.ObjectStorageHealthServiceImpl;
import com.panda.common.exception.BusinessException;
import com.panda.file.domain.vo.oss.OssHealthCheckVO;
import com.panda.file.application.storage.ObjectStorageConfigAccessor;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.application.port.StorageProvider;
import com.panda.file.application.port.StorageProviderException;
import com.panda.file.application.storage.StorageProviderRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ObjectStorageHealthServiceImplTest {

    @Mock
    private ObjectStorageConfigAccessor objectStorageConfigAccessor;

    @Mock
    private StorageProviderRegistry storageProviderRegistry;

    @Mock
    private StorageProvider storageProvider;

    @InjectMocks
    private ObjectStorageHealthServiceImpl objectStorageHealthService;

    @Test
    void checkOneMarksConfigAvailableWhenProviderCheckPasses() {
        ObjectStorageRuntimeConfig config = runtimeConfig(21L, "primary");
        when(objectStorageConfigAccessor.getById(21L)).thenReturn(Optional.of(config));
        when(storageProviderRegistry.require(config.getStorageType())).thenReturn(storageProvider);

        OssHealthCheckVO result = objectStorageHealthService.checkOne(21L);

        assertTrue(result.getSuccess());
        assertEquals(ObjectStorageRuntimeConfig.HEALTH_AVAILABLE, result.getHealthStatus());
        assertEquals("检测成功", result.getMessage());
        assertNotNull(result.getCheckTime());
        verify(storageProvider).checkHealth(config);
        verify(objectStorageConfigAccessor).updateHealthSuccess(eq(config), any(LocalDateTime.class));
    }

    @Test
    void checkOneMarksConfigUnavailableWhenProviderCheckThrows() {
        ObjectStorageRuntimeConfig config = runtimeConfig(22L, "broken");
        when(objectStorageConfigAccessor.getById(22L)).thenReturn(Optional.of(config));
        when(storageProviderRegistry.require(config.getStorageType())).thenReturn(storageProvider);
        doThrow(new StorageProviderException(
                StorageProviderException.Code.UNAVAILABLE, "S3 存储不可用"))
                .when(storageProvider).checkHealth(config);

        OssHealthCheckVO result = objectStorageHealthService.checkOne(22L);

        assertFalse(result.getSuccess());
        assertEquals(ObjectStorageRuntimeConfig.HEALTH_UNAVAILABLE, result.getHealthStatus());
        assertEquals("S3 存储不可用", result.getMessage());
        verify(objectStorageConfigAccessor).updateHealthFailure(
                eq(config), eq("S3 存储不可用"), any(LocalDateTime.class));
    }

    @Test
    void checkOneMarksConfigUnavailableForUnknownStorageType() {
        ObjectStorageRuntimeConfig config = runtimeConfig(23L, "legacy");
        when(objectStorageConfigAccessor.getById(23L)).thenReturn(Optional.of(config));
        when(storageProviderRegistry.require(config.getStorageType()))
                .thenThrow(new BusinessException("暂不支持该存储类型！"));

        OssHealthCheckVO result = objectStorageHealthService.checkOne(23L);

        assertFalse(result.getSuccess());
        assertEquals(ObjectStorageRuntimeConfig.HEALTH_UNAVAILABLE, result.getHealthStatus());
        assertEquals("暂不支持该存储类型！", result.getMessage());
        verify(objectStorageConfigAccessor).updateHealthFailure(
                eq(config), eq("暂不支持该存储类型！"), any(LocalDateTime.class));
    }

    @Test
    void checkAllEnabledDelegatesEachEnabledConfigToProvider() {
        ObjectStorageRuntimeConfig enabled = runtimeConfig(24L, "primary");
        ObjectStorageRuntimeConfig broken = runtimeConfig(25L, "broken");
        when(objectStorageConfigAccessor.listEnabledConfigs()).thenReturn(java.util.List.of(enabled, broken));
        when(storageProviderRegistry.require(enabled.getStorageType())).thenReturn(storageProvider);
        when(storageProviderRegistry.require(broken.getStorageType())).thenReturn(storageProvider);
        // strict stubs 下每个实参组合都要有匹配的桩，否则调用时抛 argument mismatch
        org.mockito.Mockito.doNothing().when(storageProvider).checkHealth(enabled);
        doThrow(new StorageProviderException(
                StorageProviderException.Code.FORBIDDEN, "S3 存储不可用"))
                .when(storageProvider).checkHealth(broken);

        var results = objectStorageHealthService.checkAllEnabled();

        assertEquals(2, results.size());
        assertTrue(results.get(0).getSuccess());
        assertFalse(results.get(1).getSuccess());
        assertSame(enabled.getId(), results.get(0).getId());
        assertSame(broken.getId(), results.get(1).getId());
    }

    private static ObjectStorageRuntimeConfig runtimeConfig(Long id, String name) {
        return ObjectStorageRuntimeConfig.builder()
                .id(id)
                .name(name)
                .storageType(ObjectStorageRuntimeConfig.STORAGE_TYPE_S3_COMPATIBLE)
                .endpoint("https://oss.example.com")
                .region("us-east-1")
                .accessKeyId("access-key")
                .accessKeySecret("secret")
                .bucketName("bucket")
                .pathPrefix("upload")
                .pathStyleAccessEnabled(true)
                .priority(10)
                .status(ObjectStorageRuntimeConfig.STATUS_ENABLED)
                .healthStatus(ObjectStorageRuntimeConfig.HEALTH_UNKNOWN)
                .failureCount(0)
                .build();
    }
}
