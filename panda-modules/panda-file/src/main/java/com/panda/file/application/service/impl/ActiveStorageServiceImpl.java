package com.panda.file.application.service.impl;

import com.panda.common.exception.BusinessException;
import com.panda.file.domain.entity.SystemOssConfig;
import com.panda.file.domain.repository.SystemOssConfigRepository;
import com.panda.file.application.service.ActiveStorageService;
import com.panda.file.application.service.SystemOssConfigService;
import com.panda.file.application.storage.ObjectStorageConfigAccessor;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.application.port.StorageProvider;
import com.panda.file.application.storage.StorageProviderRegistry;
import com.panda.common.util.ThrowUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ActiveStorageServiceImpl implements ActiveStorageService {

    private static final int MAX_SWITCH_ATTEMPTS = 3;

    private final SystemOssConfigRepository systemOssConfigRepository;
    private final ObjectStorageConfigAccessor configAccessor;
    private final StorageProviderRegistry providerRegistry;
    private final PlatformTransactionManager transactionManager;

    @Override
    public Optional<Long> findActiveStorageId() {
        SystemOssConfig active = systemOssConfigRepository.findActive();
        return active == null ? Optional.empty() : Optional.of(active.getId());
    }

    @Override
    public ObjectStorageRuntimeConfig getActiveStorage() {
        return configAccessor.getActive();
    }

    @Override
    public boolean isActive(Long storageConfigId) {
        return storageConfigId != null && findActiveStorageId().filter(storageConfigId::equals).isPresent();
    }

    @Override
    public void activate(Long storageConfigId) {
        ObjectStorageRuntimeConfig probed = configAccessor.getById(storageConfigId)
                .orElseThrow(() -> new BusinessException("存储配置不存在！"));
        requireEnabled(probed);
        StorageProvider provider = providerRegistry.require(probed.getStorageType());

        // Network and filesystem probes must not extend the row-lock transaction.
        provider.checkHealth(probed);
        configAccessor.updateHealthSuccess(probed);

        RuntimeException lastConflict = null;
        for (int attempt = 1; attempt <= MAX_SWITCH_ATTEMPTS; attempt++) {
            try {
                switchInTransaction(probed);
                return;
            } catch (DeadlockLoserDataAccessException | CannotAcquireLockException | DataIntegrityViolationException e) {
                lastConflict = e;
                if (attempt == MAX_SWITCH_ATTEMPTS) {
                    break;
                }
                Thread.onSpinWait();
            }
        }
        throw new BusinessException(lastConflict == null ? "切换活动存储失败！" : "活动存储已被并发修改，请重试！");
    }

    private void switchInTransaction(ObjectStorageRuntimeConfig probed) {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> {
            SystemOssConfig current = systemOssConfigRepository.findActiveForUpdate();
            SystemOssConfig target = current != null && Objects.equals(current.getId(), probed.getId())
                    ? current
                    : systemOssConfigRepository.findByIdForUpdate(probed.getId());
            ThrowUtil.requireNonNull(target, "存储配置不存在！");
            ThrowUtil.throwIf(!SystemOssConfigService.STATUS_ENABLED.equals(target.getStatus()), "存储配置未启用！");
            ThrowUtil.throwIf(!sameCriticalConfiguration(probed, target),
                    "存储配置在健康检测后已发生变化，请重新操作！");
            if (Boolean.TRUE.equals(target.getActive())) {
                return;
            }
            if (current != null) {
                systemOssConfigRepository.updateActive(current.getId(), false);
            }
            if (systemOssConfigRepository.updateActive(target.getId(), true) != 1) {
                throw new BusinessException("切换活动存储失败！");
            }
        });
    }

    private void requireEnabled(ObjectStorageRuntimeConfig config) {
        ThrowUtil.throwIf(!Objects.equals(config.getStatus(), ObjectStorageRuntimeConfig.STATUS_ENABLED),
                "存储配置未启用！");
        providerRegistry.require(config.getStorageType());
    }

    private boolean sameCriticalConfiguration(ObjectStorageRuntimeConfig snapshot, SystemOssConfig target) {
        return Objects.equals(snapshot.getStorageType(), target.getStorageType())
                && Objects.equals(snapshot.getEndpoint(), target.getEndpoint())
                && Objects.equals(snapshot.getRegion(), target.getRegion())
                && Objects.equals(snapshot.getAccessKeyId(), target.getAccessKeyId())
                && Objects.equals(snapshot.getAccessKeySecret(), target.getAccessKeySecret())
                && Objects.equals(snapshot.getBucketName(), target.getBucketName())
                && Objects.equals(snapshot.getPathPrefix(), target.getPathPrefix())
                && Objects.equals(snapshot.getPathStyleAccessEnabled(), target.getPathStyleAccessEnabled())
                && Objects.equals(snapshot.getLocalRootPath(), target.getLocalRootPath());
    }
}