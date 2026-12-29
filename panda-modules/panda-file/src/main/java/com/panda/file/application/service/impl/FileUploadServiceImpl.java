package com.panda.file.application.service.impl;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.exception.BusinessException;
import com.panda.file.domain.dto.file.FileUploadDTO;
import com.panda.file.domain.vo.file.FileUploadVO;
import com.panda.file.application.service.ActiveStorageService;
import com.panda.file.application.service.FileUploadService;
import com.panda.file.application.storage.ObjectStorageConfigAccessor;
import com.panda.file.domain.storage.policy.ObjectStorageKeyPolicy;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.application.port.StorageProvider;
import com.panda.file.application.storage.StorageProviderRegistry;
import com.panda.file.domain.storage.StorageWriteRequest;
import com.panda.file.domain.storage.StorageWriteResult;
import com.panda.common.util.ThrowUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.io.InputStream;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.nio.channels.SeekableByteChannel;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel;

/**
 * 文件上传服务实现类。
 *
 * <p>由后端读取全局唯一活动存储，并通过对应存储提供者完成一次写入；失败不回退到其他配置。</p>
 *
 * @author Panda
 * @since 2025-09-14
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class FileUploadServiceImpl implements FileUploadService {

    private static final int FILE_SIGNATURE_LENGTH = 16;
    private static final int MAX_OFFICE_ARCHIVE_ENTRIES_TO_INSPECT = 256;
    private static final Map<String, UploadFilePolicy> UPLOAD_FILE_POLICIES = Map.of(
            "avatar", new UploadFilePolicy(Map.of(
                    "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png", "webp", "image/webp")),
            "notification", new UploadFilePolicy(Map.of(
                    "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png", "gif", "image/gif", "webp", "image/webp")),
            "default", new UploadFilePolicy(Map.ofEntries(
                    Map.entry("jpg", "image/jpeg"), Map.entry("jpeg", "image/jpeg"),
                    Map.entry("png", "image/png"), Map.entry("gif", "image/gif"), Map.entry("webp", "image/webp"),
                    Map.entry("pdf", "application/pdf"), Map.entry("txt", "text/plain"), Map.entry("doc", "application/msword"),
                    Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
                    Map.entry("xls", "application/vnd.ms-excel"),
                    Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))));

    private final ActiveStorageService activeStorageService;
    private final StorageProviderRegistry storageProviderRegistry;
    private final ObjectStorageConfigAccessor objectStorageConfigAccessor;

    @Override
    public FileUploadVO uploadFile(FileUploadDTO fileUploadDTO) {
        MultipartFile file = fileUploadDTO.getFile();
        ThrowUtil.throwIfEmpty(file, "上传文件不能为空");
        ThrowUtil.throwIf(file.isEmpty(), "上传文件不能为空");

        String originalFileName = normalizeOriginalFileName(file.getOriginalFilename());
        ValidatedUploadFile validatedFile = validateUploadFile(file, fileUploadDTO.getDirectory(), originalFileName);

        ObjectStorageRuntimeConfig config = activeStorageService.getActiveStorage();
        StorageProvider provider = storageProviderRegistry.require(config.getStorageType());
        String objectKey = buildObjectKey(config, validatedFile.directory(), originalFileName);
        StorageWriteResult writeResult;
        try (InputStream inputStream = file.getInputStream()) {
            writeResult = provider.putObject(config, new StorageWriteRequest(
                    objectKey,
                    inputStream,
                    file.getSize(),
                    validatedFile.contentType(),
                    "default".equals(validatedFile.directory()) ? "attachment" : "inline"));
        } catch (IOException e) {
            throw new BusinessException("读取上传文件失败：" + safeMessage(e));
        } catch (RuntimeException e) {
            updateHealthFailureSafely(config, e);
            log.warn("活动存储上传失败：storageConfigId={}, storageType={}",
                    config.getId(), config.getStorageType());
            throw new BusinessException("文件上传失败，活动存储不可用！");
        }

        updateHealthSuccessSafely(config);
        log.info("文件上传成功：fileName={}, storageConfigId={}, storageType={}, objectKey={}",
                originalFileName, config.getId(), config.getStorageType(), objectKey);
        return FileUploadVO.builder()
                .url(writeResult.publicUrl())
                .fileName(originalFileName)
                .fileSize(file.getSize())
                .contentType(validatedFile.contentType())
                .uploadTime(System.currentTimeMillis())
                .storageConfigId(config.getId())
                .storageConfigName(config.getName())
                .storageType(config.getStorageType())
                .objectKey(objectKey)
                .build();
    }

    private void updateHealthSuccessSafely(ObjectStorageRuntimeConfig config) {
        try {
            objectStorageConfigAccessor.updateHealthSuccess(config);
        } catch (RuntimeException e) {
            log.warn("文件已上传，但更新存储健康状态失败：storageConfigId={}", config.getId(), e);
        }
    }

    private void updateHealthFailureSafely(ObjectStorageRuntimeConfig config, RuntimeException uploadException) {
        try {
            objectStorageConfigAccessor.updateHealthFailure(config, safeMessage(uploadException));
        } catch (RuntimeException healthException) {
            log.warn("存储上传失败后更新健康状态失败：storageConfigId={}", config.getId(), healthException);
        }
    }

    private String buildObjectKey(ObjectStorageRuntimeConfig config, String directory, String originalFileName) {
        String fileExtension = FileUtil.getSuffix(originalFileName).toLowerCase(Locale.ROOT);
        String fileName = IdUtil.simpleUUID() + "." + fileExtension;
        String dateFolder = DateUtil.format(new Date(), "yyyyMM");
        String relativeKey = String.format("%s/%s/%s", directory, dateFolder, fileName);
        if (ObjectStorageRuntimeConfig.STORAGE_TYPE_LOCAL_FILESYSTEM.equals(config.getStorageType())) {
            return relativeKey;
        }
        String pathPrefix = ObjectStorageKeyPolicy.normalizePathPrefix(config.getPathPrefix());
        return pathPrefix + "/" + relativeKey;
    }

    private String normalizeOriginalFileName(String originalFileName) {
        String fileName = StrUtil.trimToNull(originalFileName);
        ThrowUtil.throwIf(fileName == null, "文件名不能为空");
        String normalized = FileUtil.getName(fileName).replaceAll("[\\\"\r\n]+", "_");
        ThrowUtil.throwIf(StrUtil.isBlank(normalized), "文件名不能为空");
        return StrUtil.maxLength(normalized, 255);
    }

    private ValidatedUploadFile validateUploadFile(MultipartFile file, String directory, String originalFileName) {
        String normalizedDirectory = StrUtil.trimToNull(directory);
        ThrowUtil.throwIf(normalizedDirectory == null, "不支持的上传目录");
        normalizedDirectory = normalizedDirectory.toLowerCase(Locale.ROOT);
        UploadFilePolicy policy = UPLOAD_FILE_POLICIES.get(normalizedDirectory);
        ThrowUtil.throwIf(policy == null, "不支持的上传目录");

        String extension = FileUtil.getSuffix(originalFileName).toLowerCase(Locale.ROOT);
        String expectedContentType = policy.contentTypeFor(extension);
        ThrowUtil.throwIf(expectedContentType == null, "文件类型与上传目录不匹配");
        validateFileContent(file, extension);
        return new ValidatedUploadFile(normalizedDirectory, expectedContentType);
    }

    /**
     * Multipart 的 Content-Type 由客户端提供，不能作为文件类型的信任来源。
     * 对可执行上下文中的二进制格式校验固定签名；Office Open XML 额外校验其 ZIP 包目录。
     */
    private void validateFileContent(MultipartFile file, String extension) {
        try (InputStream inputStream = file.getInputStream()) {
            byte[] signature = inputStream.readNBytes(FILE_SIGNATURE_LENGTH);
            boolean valid = switch (extension) {
                case "jpg", "jpeg" -> startsWith(signature, 0xFF, 0xD8, 0xFF);
                case "png" -> startsWith(signature, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
                case "gif" -> startsWithAscii(signature, "GIF87a") || startsWithAscii(signature, "GIF89a");
                case "webp" -> startsWithAscii(signature, "RIFF") && hasAsciiAt(signature, 8, "WEBP");
                case "pdf" -> startsWithAscii(signature, "%PDF-");
                case "doc", "xls" -> startsWith(signature, 0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1);
                case "docx", "xlsx" -> hasZipSignature(signature) && hasOfficeOpenXmlDirectory(file, extension);
                case "txt" -> isPlainTextSignature(signature);
                default -> false;
            };
            ThrowUtil.throwIf(!valid, "文件内容与声明类型不匹配");
        } catch (IOException e) {
            throw new BusinessException("读取上传文件失败：" + safeMessage(e));
        }
    }

    private boolean hasOfficeOpenXmlDirectory(MultipartFile file, String extension) throws IOException {
        String requiredDirectory = "docx".equals(extension) ? "word/" : "xl/";
        boolean hasContentTypes = false;
        boolean hasRequiredDirectory = false;
        try (SeekableByteChannel channel = new SeekableInMemoryByteChannel(file.getBytes());
             ZipFile zipFile = new ZipFile(channel)) {
            var entries = zipFile.getEntries();
            for (int inspectedEntries = 0;
                 inspectedEntries < MAX_OFFICE_ARCHIVE_ENTRIES_TO_INSPECT && entries.hasMoreElements();
                inspectedEntries++) {
                ZipArchiveEntry entry = entries.nextElement();
                String name = entry.getName();
                hasRequiredDirectory |= name.startsWith(requiredDirectory);
                if (entry.isDirectory()) {
                    if (hasContentTypes && hasRequiredDirectory) {
                        return true;
                    }
                    continue;
                }
                if (!zipFile.canReadEntryData(entry)) {
                    return false;
                }
                hasContentTypes |= "[Content_Types].xml".equals(name);
                if (hasContentTypes && hasRequiredDirectory) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasZipSignature(byte[] signature) {
        return startsWith(signature, 0x50, 0x4B, 0x03, 0x04)
                || startsWith(signature, 0x50, 0x4B, 0x05, 0x06)
                || startsWith(signature, 0x50, 0x4B, 0x07, 0x08);
    }

    private boolean isPlainTextSignature(byte[] signature) {
        for (byte value : signature) {
            int unsignedValue = Byte.toUnsignedInt(value);
            if (unsignedValue == 0 || (unsignedValue < 0x20 && unsignedValue != '\n' && unsignedValue != '\r' && unsignedValue != '\t')) {
                return false;
            }
        }
        return true;
    }

    private boolean startsWith(byte[] value, int... prefix) {
        if (value.length < prefix.length) {
            return false;
        }
        for (int index = 0; index < prefix.length; index++) {
            if (Byte.toUnsignedInt(value[index]) != prefix[index]) {
                return false;
            }
        }
        return true;
    }

    private boolean startsWithAscii(byte[] value, String prefix) {
        return hasAsciiAt(value, 0, prefix);
    }

    private boolean hasAsciiAt(byte[] value, int offset, String expected) {
        if (value.length < offset + expected.length()) {
            return false;
        }
        for (int index = 0; index < expected.length(); index++) {
            if (value[offset + index] != (byte) expected.charAt(index)) {
                return false;
            }
        }
        return true;
    }

    private String safeMessage(Throwable throwable) {
        String message = StrUtil.blankToDefault(throwable.getMessage(), throwable.getClass().getSimpleName());
        return StrUtil.maxLength(message.replaceAll("(?i)(accessKeySecret|secret|password|token)=\\S+", "$1=***"), 500);
    }

    private record UploadFilePolicy(Map<String, String> contentTypes) {

        private String contentTypeFor(String extension) {
            return contentTypes.get(extension);
        }
    }

    private record ValidatedUploadFile(String directory, String contentType) {
    }
}
