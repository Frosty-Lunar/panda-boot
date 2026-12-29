package com.panda.file.application.service.impl;

import org.springframework.resilience.annotation.Retryable;
import cn.hutool.core.util.StrUtil;
import com.panda.common.exception.BusinessException;
import com.panda.file.domain.vo.oss.OssHealthCheckVO;
import com.panda.file.application.service.ObjectStorageHealthService;
import com.panda.file.application.storage.ObjectStorageConfigAccessor;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.application.storage.ObjectStorageSensitiveDataSanitizer;
import com.panda.file.application.storage.StorageProviderRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 对象存储健康检测服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ObjectStorageHealthServiceImpl implements ObjectStorageHealthService {

    private static final int LAST_ERROR_MAX_LENGTH = 1000;

    private final ObjectStorageConfigAccessor objectStorageConfigAccessor;
    private final StorageProviderRegistry storageProviderRegistry;

    @Retryable(maxRetries = 1, delay = 500)
    @Override
    public OssHealthCheckVO checkOne(Long id) {
        ObjectStorageRuntimeConfig config = objectStorageConfigAccessor.getById(id)
                .orElseThrow(() -> new BusinessException("存储配置不存在！"));
        return checkConfig(config);
    }

    @Override
    public List<OssHealthCheckVO> checkAllEnabled() {
        return objectStorageConfigAccessor.listEnabledConfigs().stream()
                .map(this::checkConfig)
                .toList();
    }

    private OssHealthCheckVO checkConfig(ObjectStorageRuntimeConfig config) {
        LocalDateTime checkTime = LocalDateTime.now();
        try {
            if (config == null) {
                throw new BusinessException("存储配置不能为空");
            }
            storageProviderRegistry.require(config.getStorageType()).checkHealth(config);
            objectStorageConfigAccessor.updateHealthSuccess(config, checkTime);
            return buildResult(config, ObjectStorageRuntimeConfig.HEALTH_AVAILABLE, true, "检测成功", checkTime);
        } catch (Exception e) {
            String message = sanitizeError(e);
            objectStorageConfigAccessor.updateHealthFailure(config, message, checkTime);
            Long storageConfigId = config == null ? null : config.getId();
            log.warn("存储健康检测失败：storageConfigId={}, message={}", storageConfigId, message);
            return buildResult(config, ObjectStorageRuntimeConfig.HEALTH_UNAVAILABLE, false, message, checkTime);
        }
    }

    private OssHealthCheckVO buildResult(ObjectStorageRuntimeConfig config, Integer healthStatus,
                                         Boolean success, String message, LocalDateTime checkTime) {
        return OssHealthCheckVO.builder()
                .id(config.getId())
                .name(config.getName())
                .healthStatus(healthStatus)
                .success(success)
                .message(message)
                .checkTime(checkTime)
                .build();
    }

    private String sanitizeError(Exception e) {
        String message = StrUtil.blankToDefault(e.getMessage(), e.getClass().getSimpleName());
        return StrUtil.maxLength(ObjectStorageSensitiveDataSanitizer.redact(message), LAST_ERROR_MAX_LENGTH);
    }
}
