package com.panda.file.application.storage;

import com.panda.common.exception.BusinessException;
import com.panda.file.domain.entity.SystemOssConfig;
import com.panda.file.application.service.SystemOssConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;

/**
 * Converts persistence entities into immutable-by-convention runtime snapshots.
 * Credentials and physical roots never leave this backend storage boundary.
 */
@Component
@RequiredArgsConstructor
public class ObjectStorageConfigAccessor {

    private final SystemOssConfigService systemOssConfigService;

    public ObjectStorageRuntimeConfig getActive() {
        return toRuntimeConfig(systemOssConfigService.getActiveConfig());
    }

    public List<ObjectStorageRuntimeConfig> listEnabledConfigs() {
        return systemOssConfigService.listEnabledConfigs().stream()
                .map(this::toRuntimeConfig)
                .sorted(displayComparator())
                .toList();
    }

    public List<ObjectStorageRuntimeConfig> listAllConfigs() {
        return systemOssConfigService.listAllConfigs().stream()
                .map(this::toRuntimeConfig)
                .sorted(displayComparator())
                .toList();
    }

    public Optional<ObjectStorageRuntimeConfig> getById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(systemOssConfigService.getById(id)).map(this::toRuntimeConfig);
    }

    public ObjectStorageRuntimeConfig toRuntimeConfig(SystemOssConfig source) {
        if (source == null) {
            throw new BusinessException("存储配置不存在！");
        }
        return ObjectStorageRuntimeConfig.builder()
                .id(source.getId())
                .name(source.getName())
                .storageType(source.getStorageType())
                .endpoint(source.getEndpoint())
                .region(source.getRegion())
                .accessKeyId(source.getAccessKeyId())
                .accessKeySecret(source.getAccessKeySecret())
                .bucketName(source.getBucketName())
                .pathPrefix(source.getPathPrefix())
                .publicBaseUrl(source.getPublicBaseUrl())
                .pathStyleAccessEnabled(source.getPathStyleAccessEnabled())
                .localRootPath(source.getLocalRootPath())
                .priority(source.getPriority())
                .status(source.getStatus())
                .active(source.getActive())
                .healthStatus(source.getHealthStatus())
                .lastCheckTime(source.getLastCheckTime())
                .failureCount(source.getFailureCount())
                .build();
    }

    public void updateHealthSuccess(ObjectStorageRuntimeConfig config) {
        updateHealthSuccess(config, LocalDateTime.now());
    }

    public void updateHealthSuccess(ObjectStorageRuntimeConfig config, LocalDateTime checkTime) {
        if (config == null || config.getId() == null) {
            return;
        }
        if (!Boolean.TRUE.equals(systemOssConfigService.updateHealthSuccess(config.getId(), checkTime))) {
            throw new BusinessException("更新存储健康状态失败");
        }
    }

    public void updateHealthFailure(ObjectStorageRuntimeConfig config, String errorMessage) {
        updateHealthFailure(config, errorMessage, LocalDateTime.now());
    }

    public void updateHealthFailure(ObjectStorageRuntimeConfig config, String errorMessage, LocalDateTime checkTime) {
        if (config == null || config.getId() == null) {
            return;
        }
        String sanitized = ObjectStorageSensitiveDataSanitizer.redact(errorMessage);
        if (!Boolean.TRUE.equals(systemOssConfigService.updateHealthFailure(config.getId(), sanitized, checkTime))) {
            throw new BusinessException("更新存储健康状态失败");
        }
    }

    private Comparator<ObjectStorageRuntimeConfig> displayComparator() {
        return Comparator
                .comparing((ObjectStorageRuntimeConfig config) -> !Boolean.TRUE.equals(config.getActive()))
                .thenComparing(config -> config.getPriority() == null ? Integer.MAX_VALUE : config.getPriority())
                .thenComparing(config -> config.getId() == null ? Long.MAX_VALUE : config.getId());
    }
}