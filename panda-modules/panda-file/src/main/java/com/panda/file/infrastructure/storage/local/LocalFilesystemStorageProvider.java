package com.panda.file.infrastructure.storage.local;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import com.panda.file.domain.storage.FileCenterBrowseResult;
import com.panda.file.domain.storage.FileCenterObjectContent;
import com.panda.file.domain.storage.FileCenterObjectMetadata;

import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.domain.storage.StorageDirectory;
import com.panda.file.domain.storage.StorageObject;
import com.panda.file.application.port.StorageProvider;
import com.panda.file.application.port.StorageProviderException;
import com.panda.file.domain.storage.StorageWriteRequest;
import com.panda.file.domain.storage.StorageWriteResult;

public class LocalFilesystemStorageProvider implements StorageProvider {

    private static final String PUBLIC_ROUTE_PREFIX = "/public/storage/files/";
    private static final String TEMPORARY_FILE_PREFIX = ".panda-upload-";
    private static final String HEALTH_PROBE_FILE_PREFIX = ".panda-storage-probe-";

    @Override
    public String storageType() {
        return ObjectStorageRuntimeConfig.STORAGE_TYPE_LOCAL_FILESYSTEM;
    }

    @Override
    public StorageWriteResult putObject(ObjectStorageRuntimeConfig config, StorageWriteRequest request) {
        Path root = LocalFilesystemPathPolicy.requireRootForAccess(config.getLocalRootPath());
        Path target = LocalFilesystemPathPolicy.prepareWriteTarget(root, request.objectKey());
        Path temporary = target.resolveSibling(TEMPORARY_FILE_PREFIX + UUID.randomUUID() + ".tmp");
        try {
            long written;
            try (OutputStream output = Files.newOutputStream(temporary,
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE,
                    LinkOption.NOFOLLOW_LINKS)) {
                written = transfer(request.inputStream(), output);
            }
            if (written != request.contentLength()) {
                throw new IOException("content length mismatch");
            }
            try {
                LocalFilesystemPathPolicy.requireSafeWriteParent(root, target);
                Files.createLink(target, temporary);
            } catch (FileAlreadyExistsException e) {
                throw new StorageProviderException(StorageProviderException.Code.CONFLICT, "文件已存在");
            } catch (UnsupportedOperationException e) {
                throw new IOException("atomic no-replace publication unavailable", e);
            }
            return new StorageWriteResult(publicUrl(config.getId(), request.objectKey()));
        } catch (StorageProviderException e) {
            throw e;
        } catch (IOException | SecurityException e) {
            throw new StorageProviderException(StorageProviderException.Code.IO_ERROR, "本地存储写入失败");
        } finally {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException ignored) {
                // The upload already failed; never replace the primary sanitized error with cleanup details.
            }
        }
    }

    @Override
    public void checkHealth(ObjectStorageRuntimeConfig config) {
        LocalFilesystemPathPolicy.requireUsableRoot(config.getLocalRootPath());
    }

    @Override
    public FileCenterBrowseResult listObjects(ObjectStorageRuntimeConfig config, String prefix,
                                              String continuationToken, int pageSize) {
        Path root = LocalFilesystemPathPolicy.requireRootForAccess(config.getLocalRootPath());
        String normalizedPrefix = LocalFilesystemPathPolicy.requirePrefix(prefix);
        PrefixParts parts = splitPrefix(normalizedPrefix);
        Path directory = LocalFilesystemPathPolicy.resolveExistingDirectory(root, parts.directory());
        List<BrowseEntry> entries = new ArrayList<>();
        try (DirectoryStream<Path> children = Files.newDirectoryStream(directory)) {
            for (Path child : children) {
                String name = child.getFileName().toString();
                if (isInternalName(name) || !name.startsWith(parts.namePrefix())) {
                    continue;
                }
                String logicalKey = parts.directory() + name;
                if (Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS)) {
                    LocalFilesystemPathPolicy.resolveExistingDirectory(root, logicalKey + "/");
                    entries.add(BrowseEntry.directory(logicalKey + "/"));
                } else if (Files.isRegularFile(child, LinkOption.NOFOLLOW_LINKS)) {
                    Path file = LocalFilesystemPathPolicy.resolveExistingFile(root, logicalKey);
                    entries.add(BrowseEntry.file(toStorageObject(file, logicalKey)));
                }
            }
        } catch (StorageProviderException e) {
            throw e;
        } catch (IOException | SecurityException e) {
            throw new StorageProviderException(StorageProviderException.Code.IO_ERROR, "本地文件列表读取失败");
        }

        entries.sort(Comparator.comparing(BrowseEntry::key));
        int start = cursorStart(entries, continuationToken);
        int end = Math.min(start + pageSize, entries.size());
        List<BrowseEntry> page = entries.subList(start, end);
        String nextToken = end < entries.size() && !page.isEmpty() ? page.getLast().key() : null;
        return new FileCenterBrowseResult(
                page.stream().filter(BrowseEntry::directory).map(item -> new StorageDirectory(item.key())).toList(),
                page.stream().filter(item -> !item.directory()).map(BrowseEntry::object).toList(),
                nextToken,
                end < entries.size());
    }

    @Override
    public FileCenterObjectMetadata headObject(ObjectStorageRuntimeConfig config, String objectKey) {
        requireExternallyVisibleKey(objectKey);
        Path root = LocalFilesystemPathPolicy.requireRootForAccess(config.getLocalRootPath());
        Path file = LocalFilesystemPathPolicy.resolveExistingFile(root, objectKey);
        try {
            String contentType = Files.probeContentType(file);
            long size = Files.size(file);
            String etag = Long.toHexString(size) + '-' + Long.toHexString(Files.getLastModifiedTime(file).toMillis());
            return new FileCenterObjectMetadata(objectKey, size, contentType, etag);
        } catch (IOException | SecurityException e) {
            throw new StorageProviderException(StorageProviderException.Code.IO_ERROR, "本地文件信息读取失败");
        }
    }

    @Override
    public FileCenterObjectContent openObject(ObjectStorageRuntimeConfig config, String objectKey) {
        requireExternallyVisibleKey(objectKey);
        Path root = LocalFilesystemPathPolicy.requireRootForAccess(config.getLocalRootPath());
        Path file = LocalFilesystemPathPolicy.resolveExistingFile(root, objectKey);
        try {
            InputStream input = Files.newInputStream(file, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
            return new FileCenterObjectContent(input);
        } catch (IOException | SecurityException e) {
            throw new StorageProviderException(StorageProviderException.Code.IO_ERROR, "本地文件读取失败");
        }
    }

    public static String encodeKeyToken(String objectKey) {
        String key = LocalFilesystemPathPolicy.requireObjectKey(objectKey);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String publicUrl(Long storageConfigId, String objectKey) {
        if (storageConfigId == null) {
            throw new StorageProviderException(StorageProviderException.Code.INVALID_CONFIG, "本地存储配置无效");
        }
        return PUBLIC_ROUTE_PREFIX + storageConfigId + '/' + encodeKeyToken(objectKey);
    }

    private static StorageObject toStorageObject(Path file, String key) {
        try {
            long size = Files.size(file);
            Instant modified = Files.getLastModifiedTime(file, LinkOption.NOFOLLOW_LINKS).toInstant();
            String etag = Long.toHexString(size) + '-' + Long.toHexString(modified.toEpochMilli());
            return new StorageObject(key, size, modified, etag, "LOCAL");
        } catch (IOException | SecurityException e) {
            throw new StorageProviderException(StorageProviderException.Code.IO_ERROR, "本地文件信息读取失败");
        }
    }

    private static PrefixParts splitPrefix(String prefix) {
        if (prefix.isEmpty()) {
            return new PrefixParts("", "");
        }
        if (prefix.endsWith("/")) {
            return new PrefixParts(prefix, "");
        }
        int slash = prefix.lastIndexOf('/');
        return slash < 0
                ? new PrefixParts("", prefix)
                : new PrefixParts(prefix.substring(0, slash + 1), prefix.substring(slash + 1));
    }

    private static int cursorStart(List<BrowseEntry> entries, String token) {
        if (token == null || token.isBlank()) {
            return 0;
        }
        String cursor = requireCursor(token);
        int index = 0;
        while (index < entries.size() && entries.get(index).key().compareTo(cursor) <= 0) {
            index++;
        }
        return index;
    }

    private static String requireCursor(String token) {
        return token.endsWith("/")
                ? LocalFilesystemPathPolicy.requirePrefix(token)
                : LocalFilesystemPathPolicy.requireObjectKey(token);
    }

    private static void requireExternallyVisibleKey(String objectKey) {
        String key = LocalFilesystemPathPolicy.requireObjectKey(objectKey);
        for (String segment : key.split("/")) {
            if (isInternalName(segment)) {
                throw new StorageProviderException(StorageProviderException.Code.NOT_FOUND, "文件不存在");
            }
        }
    }

    private static boolean isInternalName(String name) {
        return name.startsWith(TEMPORARY_FILE_PREFIX) || name.startsWith(HEALTH_PROBE_FILE_PREFIX);
    }

    private static long transfer(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[64 * 1024];
        long total = 0;
        int read;
        while ((read = input.read(buffer)) >= 0) {
            if (read == 0) {
                continue;
            }
            output.write(buffer, 0, read);
            total += read;
        }
        return total;
    }

    private record PrefixParts(String directory, String namePrefix) {
    }

    private record BrowseEntry(String key, boolean directory, StorageObject object) {
        private static BrowseEntry directory(String key) {
            return new BrowseEntry(key, true, null);
        }

        private static BrowseEntry file(StorageObject object) {
            return new BrowseEntry(object.key(), false, object);
        }
    }
}