package com.panda.file.application.service.impl;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.entity.PageResult;
import com.panda.common.exception.BusinessException;
import com.panda.common.util.ThrowUtil;
import com.panda.file.application.assembler.SystemOssConfigAssembler;
import com.panda.file.domain.dto.oss.AddSystemOssConfigDTO;
import com.panda.file.domain.dto.oss.QuerySystemOssConfigDTO;
import com.panda.file.domain.dto.oss.UpdateSystemOssConfigDTO;
import com.panda.file.domain.entity.SystemOssConfig;
import com.panda.file.domain.repository.SystemOssConfigRepository;
import com.panda.file.domain.vo.oss.FindSystemOssConfigVO;
import com.panda.file.domain.vo.oss.LocalDirBrowseVO;
import com.panda.file.domain.vo.oss.QuerySystemOssConfigVO;
import com.panda.file.application.service.SystemOssConfigService;
import com.panda.file.infrastructure.storage.local.LocalFilesystemPathPolicy;
import com.panda.file.domain.storage.policy.ObjectStorageEndpointPolicy;
import com.panda.file.domain.storage.policy.ObjectStorageKeyPolicy;
import com.panda.file.application.storage.ObjectStorageSensitiveDataSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemOssConfigServiceImpl implements SystemOssConfigService {

    private static final int LAST_ERROR_MAX_LENGTH = 1000;
    private static final int DEFAULT_PRIORITY = 0;

    private final SystemOssConfigRepository systemOssConfigRepository;

    @Override
    public SystemOssConfig getById(Long id) {
        return systemOssConfigRepository.findById(id);
    }

    @Override
    public PageResult<QuerySystemOssConfigVO> pageOssConfigs(QuerySystemOssConfigDTO dto) {
        // 不按 active 排序:激活后行位置保持稳定,避免刚操作的行跳到顶部造成"没切换"的错觉
        PageResult<SystemOssConfig> page = systemOssConfigRepository.page(dto);
        List<QuerySystemOssConfigVO> records = SystemOssConfigAssembler.INSTANCE.toQueryVOList(page.getRecords());
        for (int index = 0; index < records.size(); index++) {
            enrichViewFlags(records.get(index), page.getRecords().get(index));
        }
        return new PageResult<>(records, page.getTotal());
    }

    @Override
    public FindSystemOssConfigVO getOssConfig(Long id) {
        return toFindVO(getRequiredConfig(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean createOssConfig(AddSystemOssConfigDTO dto) {
        validateNameUnique(null, dto.getName());
        SystemOssConfig entity = SystemOssConfigAssembler.INSTANCE.toEntity(dto);
        entity.setStorageType(requireStorageType(dto.getStorageType()));
        entity.setPriority(ObjUtil.defaultIfNull(dto.getPriority(), DEFAULT_PRIORITY));
        entity.setStatus(defaultStatus(dto.getStatus()));
        entity.setActive(false);
        entity.setHealthStatus(HEALTH_UNKNOWN);
        entity.setFailureCount(0);
        normalizeAndValidate(entity, true, false);
        try {
            return systemOssConfigRepository.save(entity);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("存储配置名称已存在！");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateOssConfig(Long id, UpdateSystemOssConfigDTO dto) {
        SystemOssConfig existing = systemOssConfigRepository.findByIdForUpdate(id);
        ThrowUtil.requireNonNull(existing, "存储配置不存在！");
        validateNameUnique(id, dto.getName());

        SystemOssConfig entity = SystemOssConfigAssembler.INSTANCE.toEntity(dto);
        entity.setId(id);
        entity.setStorageType(requireStorageType(dto.getStorageType()));
        entity.setPriority(ObjUtil.defaultIfNull(dto.getPriority(), existing.getPriority()));
        ThrowUtil.throwIf(!Objects.equals(existing.getStorageType(), entity.getStorageType()),
                "存储配置创建后不能修改存储类型！");
        entity.setActive(existing.getActive());
        entity.setHealthStatus(HEALTH_UNKNOWN);
        entity.setFailureCount(0);

        boolean sameS3Type = STORAGE_TYPE_S3_COMPATIBLE.equals(existing.getStorageType())
                && STORAGE_TYPE_S3_COMPATIBLE.equals(entity.getStorageType());
        if (sameS3Type && StrUtil.isBlank(dto.getAccessKeySecret())) {
            entity.setAccessKeySecret(existing.getAccessKeySecret());
        }
        boolean sameLocalType = STORAGE_TYPE_LOCAL_FILESYSTEM.equals(existing.getStorageType())
                && STORAGE_TYPE_LOCAL_FILESYSTEM.equals(entity.getStorageType());
        if (sameLocalType && StrUtil.isBlank(dto.getLocalRootPath())) {
            entity.setLocalRootPath(existing.getLocalRootPath());
        }

        normalizeAndValidate(entity, !sameS3Type && STORAGE_TYPE_S3_COMPATIBLE.equals(entity.getStorageType()), false);
        if (Boolean.TRUE.equals(existing.getActive())) {
            ThrowUtil.throwIf(!Objects.equals(existing.getStorageType(), entity.getStorageType()),
                    "活动存储不能修改存储类型，请先切换活动存储！");
            ThrowUtil.throwIf(STORAGE_TYPE_LOCAL_FILESYSTEM.equals(existing.getStorageType())
                            && !Objects.equals(existing.getLocalRootPath(), entity.getLocalRootPath()),
                    "活动本地存储不能修改根目录，请先切换活动存储！");
            ThrowUtil.throwIf(!STATUS_ENABLED.equals(entity.getStatus()),
                    "活动存储不能停用，请先切换活动存储！");
        }
        try {
            return systemOssConfigRepository.updateConfiguration(entity) > 0;
        } catch (DuplicateKeyException e) {
            throw new BusinessException("存储配置名称已存在！");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteOssConfig(Long id) {
        SystemOssConfig existing = systemOssConfigRepository.findByIdForUpdate(id);
        ThrowUtil.requireNonNull(existing, "存储配置不存在！");
        ThrowUtil.throwIf(Boolean.TRUE.equals(existing.getActive()),
                "活动存储不能删除，请先切换活动存储！");
        return systemOssConfigRepository.removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateOssConfigStatus(Long id, Integer status) {
        validateStatus(status);
        SystemOssConfig existing = systemOssConfigRepository.findByIdForUpdate(id);
        ThrowUtil.requireNonNull(existing, "存储配置不存在！");
        ThrowUtil.throwIf(Boolean.TRUE.equals(existing.getActive()) && !STATUS_ENABLED.equals(status),
                "活动存储不能停用，请先切换活动存储！");
        if (STATUS_ENABLED.equals(status)) {
            normalizeAndValidate(existing, false, false);
        }
        SystemOssConfig update = new SystemOssConfig();
        update.setId(id);
        update.setStatus(status);
        return systemOssConfigRepository.update(update);
    }

    @Override
    public SystemOssConfig getActiveConfig() {
        SystemOssConfig config = systemOssConfigRepository.findActive();
        ThrowUtil.requireNonNull(config, "未配置活动存储！");
        ThrowUtil.throwIf(!STATUS_ENABLED.equals(config.getStatus()), "活动存储未启用！");
        normalizeAndValidate(config, false, true);
        return config;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void initializeDefaultLocalStorage(String localRootPath) {
        String normalizedRoot = LocalFilesystemPathPolicy.requireConfiguredRootPath(localRootPath);
        SystemOssConfig active = systemOssConfigRepository.findActiveForUpdate();
        SystemOssConfig systemLocal = systemOssConfigRepository.findByIdForUpdate(DEFAULT_LOCAL_CONFIG_ID);
        if (systemLocal == null) {
            ThrowUtil.throwIf(systemOssConfigRepository.existsByName(DEFAULT_LOCAL_CONFIG_NAME, null),
                    "默认本地存储配置身份冲突！");
            systemLocal = SystemOssConfig.builder()
                    .id(DEFAULT_LOCAL_CONFIG_ID)
                    .name(DEFAULT_LOCAL_CONFIG_NAME)
                    .storageType(STORAGE_TYPE_LOCAL_FILESYSTEM)
                    .localRootPath(normalizedRoot)
                    .priority(0)
                    .status(STATUS_ENABLED)
                    .active(active == null)
                    .healthStatus(HEALTH_AVAILABLE)
                    .failureCount(0)
                    .remark("系统默认本地文件存储")
                    .creator(0L)
                    .updater(0L)
                    .build();
            systemOssConfigRepository.save(systemLocal);
            return;
        }
        ThrowUtil.throwIf(!STORAGE_TYPE_LOCAL_FILESYSTEM.equals(systemLocal.getStorageType())
                        || !DEFAULT_LOCAL_CONFIG_NAME.equals(systemLocal.getName()),
                "默认本地存储配置身份冲突！");
        SystemOssConfig update = SystemOssConfig.builder()
                .id(DEFAULT_LOCAL_CONFIG_ID)
                .name(DEFAULT_LOCAL_CONFIG_NAME)
                .storageType(STORAGE_TYPE_LOCAL_FILESYSTEM)
                .localRootPath(normalizedRoot)
                .priority(0)
                .status(STATUS_ENABLED)
                .healthStatus(HEALTH_AVAILABLE)
                .failureCount(0)
                .remark(systemLocal.getRemark())
                .build();
        systemOssConfigRepository.updateConfiguration(update);
        if (active == null) {
            systemOssConfigRepository.updateActive(DEFAULT_LOCAL_CONFIG_ID, true);
        }
    }

    @Override
    public List<SystemOssConfig> listEnabledConfigs() {
        return systemOssConfigRepository.listEnabledConfigs();
    }

    @Override
    public LocalDirBrowseVO listLocalDirectories(String path) {
        if (StrUtil.isBlank(path)) {
            List<LocalDirBrowseVO.DirEntry> roots = new ArrayList<>();
            for (java.io.File root : java.io.File.listRoots()) {
                java.nio.file.Path rootPath = root.toPath();
                if (java.nio.file.Files.isDirectory(rootPath) && java.nio.file.Files.isReadable(rootPath)) {
                    String text = rootPath.toString();
                    roots.add(new LocalDirBrowseVO.DirEntry(text, text));
                }
            }
            return new LocalDirBrowseVO(null, null, roots);
        }

        java.nio.file.Path directory = LocalFilesystemPathPolicy.requireBrowsableDirectory(path);
        List<LocalDirBrowseVO.DirEntry> directories = new ArrayList<>();
        try (var stream = java.nio.file.Files.newDirectoryStream(directory)) {
            for (java.nio.file.Path child : stream) {
                if (!java.nio.file.Files.isDirectory(child)) {
                    continue;
                }
                String name = child.getFileName() == null
                        ? child.toString()
                        : child.getFileName().toString();
                directories.add(new LocalDirBrowseVO.DirEntry(name, child.toString()));
            }
        } catch (java.io.IOException exception) {
            throw new BusinessException("目录读取失败：" + StrUtil.blankToDefault(directory.toString(), path));
        }
        directories.sort(java.util.Comparator.comparing(
                LocalDirBrowseVO.DirEntry::getName, String.CASE_INSENSITIVE_ORDER));

        java.nio.file.Path parent = directory.getParent();
        return new LocalDirBrowseVO(
                directory.toString(),
                parent == null ? null : parent.toString(),
                directories
        );
    }

    @Override
    public List<SystemOssConfig> listAllConfigs() {
        return systemOssConfigRepository.listAllConfigs();
    }

    @Override
    public SystemOssConfig getAvailableConfig(Long id) {
        SystemOssConfig config = getRequiredConfig(id);
        ThrowUtil.throwIf(!STATUS_ENABLED.equals(config.getStatus()), "存储配置未启用！");
        ThrowUtil.throwIf(HEALTH_UNAVAILABLE.equals(config.getHealthStatus()), "存储配置当前不可用！");
        normalizeAndValidate(config, false, true);
        return config;
    }

    @Override
    public Boolean updateHealthSuccess(Long id, LocalDateTime checkTime) {
        LocalDateTime actualCheckTime = ObjUtil.defaultIfNull(checkTime, LocalDateTime.now());
        return systemOssConfigRepository.markHealthSuccess(id, actualCheckTime, HEALTH_AVAILABLE) > 0;
    }

    @Override
    public Boolean updateHealthFailure(Long id, String errorMessage, LocalDateTime checkTime) {
        LocalDateTime actualCheckTime = ObjUtil.defaultIfNull(checkTime, LocalDateTime.now());
        return systemOssConfigRepository.markHealthFailure(id, actualCheckTime, HEALTH_UNAVAILABLE,
                sanitizeErrorMessage(errorMessage)) > 0;
    }

    private SystemOssConfig getRequiredConfig(Long id) {
        SystemOssConfig config = systemOssConfigRepository.findById(id);
        ThrowUtil.requireNonNull(config, "存储配置不存在！");
        return config;
    }

    private void validateNameUnique(Long id, String name) {
        if (StrUtil.isBlank(name)) {
            return;
        }
        ThrowUtil.throwIf(systemOssConfigRepository.existsByName(name, id), "存储配置名称已存在！");
    }

    private void normalizeAndValidate(SystemOssConfig config, boolean requireNewSecret, boolean runtimeOnly) {
        validateStatus(config.getStatus());
        ThrowUtil.throwIf(config.getPriority() == null || config.getPriority() < 0, "优先级不能小于0！");
        String storageType = requireStorageType(config.getStorageType());
        config.setStorageType(storageType);
        if (STORAGE_TYPE_LOCAL_FILESYSTEM.equals(storageType)) {
            normalizeLocal(config, runtimeOnly);
            return;
        }
        normalizeS3(config, requireNewSecret);
    }

    private void normalizeLocal(SystemOssConfig config, boolean runtimeOnly) {
        config.setEndpoint(null);
        config.setRegion(null);
        config.setAccessKeyId(null);
        config.setAccessKeySecret(null);
        config.setBucketName(null);
        config.setPathPrefix(null);
        config.setPublicBaseUrl(null);
        config.setPathStyleAccessEnabled(null);
        String normalizedRoot = runtimeOnly
                ? LocalFilesystemPathPolicy.requireRootForAccess(config.getLocalRootPath()).toString()
                : LocalFilesystemPathPolicy.requireUsableRoot(config.getLocalRootPath()).toString();
        config.setLocalRootPath(normalizedRoot);
    }

    private void normalizeS3(SystemOssConfig config, boolean requireNewSecret) {
        config.setLocalRootPath(null);
        ThrowUtil.requireNonBlank(config.getEndpoint(), "Endpoint 不能为空！");
        ThrowUtil.requireNonBlank(config.getRegion(), "Region 不能为空！");
        ThrowUtil.requireNonBlank(config.getAccessKeyId(), "Access Key ID 不能为空！");
        ThrowUtil.requireNonBlank(config.getBucketName(), "Bucket 名称不能为空！");
        ThrowUtil.requireNonBlank(config.getPathPrefix(), "路径前缀不能为空！");
        if (requireNewSecret || STATUS_ENABLED.equals(config.getStatus())) {
            ThrowUtil.requireNonBlank(config.getAccessKeySecret(), "Access Key Secret 不能为空！");
        }
        config.setEndpoint(normalizeEndpoint(config.getEndpoint()));
        config.setPublicBaseUrl(normalizePublicBaseUrl(config.getPublicBaseUrl()));
        config.setPathPrefix(ObjectStorageKeyPolicy.normalizePathPrefix(config.getPathPrefix()));
        config.setPathStyleAccessEnabled(ObjUtil.defaultIfNull(config.getPathStyleAccessEnabled(), Boolean.FALSE));
    }

    private String requireStorageType(String storageType) {
        String normalized = StrUtil.trimToNull(storageType);
        ThrowUtil.throwIf(!STORAGE_TYPE_S3_COMPATIBLE.equals(normalized)
                        && !STORAGE_TYPE_LOCAL_FILESYSTEM.equals(normalized),
                "存储类型非法！");
        return normalized;
    }

    private Integer defaultStatus(Integer status) {
        return ObjUtil.defaultIfNull(status, STATUS_ENABLED);
    }

    private void validateStatus(Integer status) {
        ThrowUtil.throwIf(!List.of(STATUS_ENABLED, STATUS_DISABLED).contains(status), "状态非法！");
    }

    private String normalizeEndpoint(String endpoint) {
        try {
            return ObjectStorageEndpointPolicy.normalizeEndpoint(endpoint);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(e.getMessage());
        }
    }

    private String normalizePublicBaseUrl(String publicBaseUrl) {
        try {
            return ObjectStorageEndpointPolicy.normalizePublicBaseUrl(publicBaseUrl);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(e.getMessage());
        }
    }

    private QuerySystemOssConfigVO toQueryVO(SystemOssConfig entity) {
        QuerySystemOssConfigVO vo = SystemOssConfigAssembler.INSTANCE.toQueryVO(entity);
        enrichViewFlags(vo, entity);
        return vo;
    }

    private void enrichViewFlags(QuerySystemOssConfigVO vo, SystemOssConfig entity) {
        vo.setSecretConfigured(StrUtil.isNotBlank(entity.getAccessKeySecret()));
        vo.setLocalRootConfigured(StrUtil.isNotBlank(entity.getLocalRootPath()));
    }

    private FindSystemOssConfigVO toFindVO(SystemOssConfig entity) {
        FindSystemOssConfigVO vo = SystemOssConfigAssembler.INSTANCE.toFindVO(entity);
        vo.setSecretConfigured(StrUtil.isNotBlank(entity.getAccessKeySecret()));
        vo.setLocalRootConfigured(StrUtil.isNotBlank(entity.getLocalRootPath()));
        return vo;
    }

    private String sanitizeErrorMessage(String errorMessage) {
        return StrUtil.maxLength(
                StrUtil.trimToNull(ObjectStorageSensitiveDataSanitizer.redact(errorMessage)), LAST_ERROR_MAX_LENGTH);
    }
}
