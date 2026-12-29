package com.panda.storage;

import com.panda.file.application.storage.ObjectStorageConfigAccessor;
import com.panda.file.domain.entity.SystemOssConfig;
import com.panda.file.application.service.SystemOssConfigService;
import org.junit.jupiter.api.Test;
import com.panda.common.exception.BusinessException;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;

@ExtendWith(MockitoExtension.class)
class ObjectStorageConfigAccessorTest {

    @Mock
    private SystemOssConfigService systemOssConfigService;

    @Test
    void listEnabledConfigsMapsTypedServiceConfigsAndSortsActiveThenPriorityThenId() {
        SystemOssConfig inactiveLowPriority = config(5L, 1, 0, 1);
        SystemOssConfig active = config(8L, 0, 0, 0);
        active.setActive(true);
        when(systemOssConfigService.listEnabledConfigs()).thenReturn(List.of(
                inactiveLowPriority, active, config(2L, 1, 0, 1)
        ));

        ObjectStorageConfigAccessor accessor = new ObjectStorageConfigAccessor(systemOssConfigService);

        List<Long> ids = accessor.listEnabledConfigs().stream()
                .map(ObjectStorageRuntimeConfig::getId)
                .toList();

        assertEquals(List.of(8L, 2L, 5L), ids);
    }

    @Test
    void updateHealthFailureRedactsSensitiveDetailsBeforePersisting() {
        when(systemOssConfigService.updateHealthFailure(eq(9L), anyString(), any(LocalDateTime.class))).thenReturn(true);
        ObjectStorageRuntimeConfig runtimeConfig = ObjectStorageRuntimeConfig.builder()
                .id(9L)
                .failureCount(1)
                .build();
        LocalDateTime checkTime = LocalDateTime.of(2026, 7, 10, 9, 30);

        new ObjectStorageConfigAccessor(systemOssConfigService).updateHealthFailure(
                runtimeConfig,
                "secret: top token=raw credential: leaked",
                checkTime
        );

        ArgumentCaptor<String> messageCaptor = ArgumentCaptor.forClass(String.class);
        verify(systemOssConfigService).updateHealthFailure(eq(9L), messageCaptor.capture(), eq(checkTime));
        assertEquals("secret=*** token=*** credential=***", messageCaptor.getValue());
    }

    @Test
    void updateHealthFailureFailsWhenTypedServiceDoesNotPersist() {
        when(systemOssConfigService.updateHealthFailure(eq(10L), anyString(), any(LocalDateTime.class))).thenReturn(false);
        ObjectStorageRuntimeConfig runtimeConfig = ObjectStorageRuntimeConfig.builder()
                .id(10L)
                .failureCount(1)
                .build();

        assertThrows(BusinessException.class, () -> new ObjectStorageConfigAccessor(systemOssConfigService).updateHealthFailure(
                runtimeConfig,
                "connection failed",
                LocalDateTime.of(2026, 7, 10, 9, 45)
        ));
        verify(systemOssConfigService, never()).updateById(any(SystemOssConfig.class));
    }

    private static SystemOssConfig config(Long id, int priority, int status, int healthStatus) {
        SystemOssConfig config = new SystemOssConfig();
        config.setId(id);
        config.setName("oss-" + id);
        config.setPriority(priority);
        config.setStatus(status);
        config.setHealthStatus(healthStatus);
        config.setEndpoint("https://oss.example.com");
        config.setRegion("us-east-1");
        config.setAccessKeyId("access-key");
        config.setAccessKeySecret("secret");
        config.setBucketName("bucket");
        config.setPathPrefix("upload");
        config.setPathStyleAccessEnabled(true);
        return config;
    }
}
