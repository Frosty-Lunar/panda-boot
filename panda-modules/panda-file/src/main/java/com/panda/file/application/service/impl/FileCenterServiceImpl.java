package com.panda.file.application.service.impl;

import cn.hutool.core.util.StrUtil;
import com.panda.common.exception.BusinessException;
import com.panda.file.domain.dto.filecenter.FileCenterListObjectsDTO;
import com.panda.file.domain.dto.filecenter.FileCenterObjectRequestDTO;
import com.panda.file.domain.vo.filecenter.FileCenterCapabilitiesVO;
import com.panda.file.domain.vo.filecenter.FileCenterDirectoryVO;
import com.panda.file.domain.vo.filecenter.FileCenterObjectListVO;
import com.panda.file.domain.vo.filecenter.FileCenterObjectVO;
import com.panda.file.domain.vo.filecenter.FileCenterStorageVO;
import com.panda.file.application.service.FileCenterService;
import com.panda.file.domain.storage.FileCenterBrowseResult;
import com.panda.file.application.storage.FileCenterContinuationTokenCodec;
import com.panda.file.domain.storage.FileCenterObjectContent;
import com.panda.file.domain.storage.FileCenterObjectMetadata;
import com.panda.file.application.storage.FileCenterPreviewPolicy;
import com.panda.file.application.storage.FileCenterStreamResource;
import com.panda.file.application.storage.ObjectStorageConfigAccessor;
import com.panda.file.application.storage.ObjectStorageObjectKeyValidator;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.application.storage.ObjectStorageSensitiveDataSanitizer;
import com.panda.file.domain.storage.StorageDirectory;
import com.panda.file.domain.storage.StorageObject;
import com.panda.file.application.port.StorageProvider;
import com.panda.file.application.port.StorageProviderException;
import com.panda.file.application.storage.StorageProviderRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileCenterServiceImpl implements FileCenterService {

    private static final int DEFAULT_PAGE_SIZE = 100;

    private final ObjectStorageConfigAccessor objectStorageConfigAccessor;
    private final StorageProviderRegistry storageProviderRegistry;

    @Override
    public List<FileCenterStorageVO> listStorages() {
        return objectStorageConfigAccessor.listEnabledConfigs().stream()
                .map(this::toStorageVO)
                .toList();
    }

    @Override
    public FileCenterObjectListVO listObjects(FileCenterListObjectsDTO dto) {
        ObjectStorageRuntimeConfig config = requireAvailableConfig(dto.getStorageConfigId());
        StorageProvider provider = storageProviderRegistry.require(config.getStorageType());
        String directory = ObjectStorageObjectKeyValidator.requirePrefix(dto.getDirectory());
        String namePrefix = dto.getNamePrefix() == null
                ? ""
                : ObjectStorageObjectKeyValidator.requirePrefix(dto.getNamePrefix());
        String queryPrefix = ObjectStorageObjectKeyValidator.requireCombinedPrefix(directory, namePrefix);
        String providerToken = FileCenterContinuationTokenCodec.decode(
                dto.getContinuationToken(), config.getId(), directory, namePrefix);
        int pageSize = dto.getPageSize() == null ? DEFAULT_PAGE_SIZE : dto.getPageSize();
        try {
            FileCenterBrowseResult result = provider.listObjects(config, queryPrefix, providerToken, pageSize);
            return FileCenterObjectListVO.builder()
                    .storageId(config.getId())
                    .root("")
                    .directory(directory)
                    .directories(result.directories().stream()
                            .map(item -> toDirectoryVO(item, directory))
                            .toList())
                    .objects(result.objects().stream()
                            .filter(object -> !object.key().equals(directory))
                            .map(this::toObjectVO)
                            .toList())
                    .nextContinuationToken(FileCenterContinuationTokenCodec.encode(
                            config.getId(), directory, namePrefix, result.nextContinuationToken()))
                    .truncated(result.truncated())
                    .build();
        } catch (BusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            markStorageFailure(config, e);
            throw storageFailure(e, "读取文件列表失败，请稍后重试！");
        }
    }

    @Override
    public FileCenterStreamResource preparePreview(FileCenterObjectRequestDTO dto) {
        FileCenterStreamResource resource = prepareObject(dto);
        FileCenterPreviewPolicy.PreviewDecision decision = FileCenterPreviewPolicy.classify(
                resource.objectKey(), resource.contentType(), resource.contentLength());
        if (!decision.previewable()) {
            throw new BusinessException(decision.disabledReason());
        }
        return resource;
    }

    @Override
    public FileCenterStreamResource prepareDownload(FileCenterObjectRequestDTO dto) {
        return prepareObject(dto);
    }

    @Override
    public void streamObject(FileCenterStreamResource resource, OutputStream outputStream) throws IOException {
        try (FileCenterObjectContent content = resource.provider()
                .openObject(resource.config(), resource.objectKey())) {
            content.inputStream().transferTo(outputStream);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            markStorageFailure(resource.config(), e);
            throw new IOException("文件内容流读取失败", e);
        }
    }

    private FileCenterStreamResource prepareObject(FileCenterObjectRequestDTO dto) {
        ObjectStorageRuntimeConfig config = requireAvailableConfig(dto.getStorageConfigId());
        StorageProvider provider = storageProviderRegistry.require(config.getStorageType());
        String objectKey = ObjectStorageObjectKeyValidator.requireObjectKey(dto.getObjectKey());
        try {
            FileCenterObjectMetadata metadata = provider.headObject(config, objectKey);
            return new FileCenterStreamResource(
                    config,
                    provider,
                    objectKey,
                    safeFileName(objectKey),
                    metadata.contentLength(),
                    StrUtil.blankToDefault(metadata.contentType(), "application/octet-stream"));
        } catch (StorageProviderException e) {
            if (e.getCode() == StorageProviderException.Code.NOT_FOUND) {
                throw new BusinessException("文件不存在！");
            }
            markStorageFailure(config, e);
            throw storageFailure(e, "读取文件信息失败，请稍后重试！");
        } catch (BusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            markStorageFailure(config, e);
            throw storageFailure(e, "读取文件信息失败，请稍后重试！");
        }
    }

    private ObjectStorageRuntimeConfig requireAvailableConfig(Long id) {
        ObjectStorageRuntimeConfig config = objectStorageConfigAccessor.getById(id)
                .orElseThrow(() -> new BusinessException("存储配置不存在！"));
        if (!Integer.valueOf(ObjectStorageRuntimeConfig.STATUS_ENABLED).equals(config.getStatus())) {
            throw new BusinessException("存储配置未启用！");
        }
        // Enabled controls File Center access. Health is operational state only:
        // a stale failed check must not prevent a later browse/download attempt.
        storageProviderRegistry.require(config.getStorageType());
        return config;
    }

    private FileCenterStorageVO toStorageVO(ObjectStorageRuntimeConfig config) {
        String disabledReason = capabilityDisabledReason(config);
        boolean enabled = disabledReason == null;
        boolean s3 = ObjectStorageRuntimeConfig.STORAGE_TYPE_S3_COMPATIBLE.equals(config.getStorageType());
        return FileCenterStorageVO.builder()
                .id(config.getId())
                .name(config.getName())
                .storageType(config.getStorageType())
                .endpointHost(s3 ? endpointHost(config.getEndpoint()) : null)
                .bucketName(s3 ? config.getBucketName() : null)
                .pathPrefix(s3 ? config.getPathPrefix() : "")
                .status(config.getStatus())
                .active(config.getActive())
                .healthStatus(config.getHealthStatus())
                .lastCheckTime(config.getLastCheckTime())
                .capabilities(FileCenterCapabilitiesVO.builder()
                        .browse(enabled)
                        .preview(enabled)
                        .download(enabled)
                        .disabledReason(disabledReason)
                        .build())
                .build();
    }

    private String capabilityDisabledReason(ObjectStorageRuntimeConfig config) {
        if (!Integer.valueOf(ObjectStorageRuntimeConfig.STATUS_ENABLED).equals(config.getStatus())) {
            return "存储配置未启用";
        }
        return storageProviderRegistry.supports(config.getStorageType())
                ? null
                : "该存储类型暂不支持文件浏览";
    }

    private FileCenterDirectoryVO toDirectoryVO(StorageDirectory directoryEntry, String directory) {
        String prefix = directoryEntry.prefix();
        String relative = prefix.startsWith(directory) ? prefix.substring(directory.length()) : prefix;
        String name = relative.endsWith("/") ? relative.substring(0, relative.length() - 1) : relative;
        return FileCenterDirectoryVO.builder().name(name).prefix(prefix).build();
    }

    private FileCenterObjectVO toObjectVO(StorageObject object) {
        String key = object.key();
        FileCenterPreviewPolicy.PreviewDecision preview = FileCenterPreviewPolicy.classify(key, null, object.size());
        return FileCenterObjectVO.builder()
                .key(key)
                .name(objectName(key))
                .extension(FileCenterPreviewPolicy.extension(key))
                .size(object.size())
                .lastModified(object.lastModified())
                .etag(object.etag())
                .storageClass(object.storageClass())
                .previewCategory(preview.category())
                .previewable(preview.previewable())
                .previewDisabledReason(preview.disabledReason())
                .build();
    }

    private String endpointHost(String endpoint) {
        if (StrUtil.isBlank(endpoint)) {
            return null;
        }
        try {
            URI uri = URI.create(endpoint);
            return uri.getPort() > 0 ? uri.getHost() + ":" + uri.getPort() : uri.getHost();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String safeFileName(String objectKey) {
        String name = objectName(objectKey).replaceAll("[\\p{Cntrl}]", "_");
        return StrUtil.isBlank(name) ? "download" : StrUtil.maxLength(name, 255);
    }

    private String objectName(String objectKey) {
        int slash = objectKey.lastIndexOf('/');
        return slash >= 0 ? objectKey.substring(slash + 1) : objectKey;
    }

    private void markStorageFailure(ObjectStorageRuntimeConfig config, Exception exception) {
        String message = ObjectStorageSensitiveDataSanitizer.redact(
                StrUtil.blankToDefault(exception.getMessage(), exception.getClass().getSimpleName()));
        try {
            objectStorageConfigAccessor.updateHealthFailure(config, StrUtil.maxLength(message, 1000));
        } catch (RuntimeException healthException) {
            log.warn("更新文件中心存储健康状态失败：storageConfigId={}", config.getId());
        }
    }

    private BusinessException storageFailure(RuntimeException cause, String publicMessage) {
        log.warn("文件中心存储调用失败：exceptionType={}", cause.getClass().getSimpleName());
        return new BusinessException(publicMessage);
    }
}
