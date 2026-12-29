package com.panda.file.infrastructure.storage.local;

import cn.hutool.core.util.StrUtil;
import com.panda.common.exception.BusinessException;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.regex.Pattern;
import com.panda.file.application.port.StorageProviderException;

/**
 * Local storage accepts logical UTF-8 keys only. Every filesystem operation must
 * resolve through this policy so lexical and real-path boundaries stay identical.
 */
public final class LocalFilesystemPathPolicy {

    public static final int MAX_KEY_UTF8_BYTES = 1024;
    public static final int MAX_SEGMENT_UTF8_BYTES = 255;
    public static final int MAX_DEPTH = 32;
    private static final Pattern DRIVE_PREFIX = Pattern.compile("^[A-Za-z]:.*");
    private static final Pattern PERCENT_ENCODING = Pattern.compile("%[0-9A-Fa-f]{2}");
    private static final LinkOption[] NO_FOLLOW = {LinkOption.NOFOLLOW_LINKS};

    private LocalFilesystemPathPolicy() {
    }

    public static String requireConfiguredRootPath(String value) {
        return configuredRoot(value).toString();
    }

    /**
     * 目录浏览:校验绝对路径且为存在、可读的目录,返回规范化路径;不要求可写
     * (浏览只读,最终保存时仍由 {@link #requireUsableRoot} 校验可写)。
     */
    public static Path requireBrowsableDirectory(String value) {
        try {
            Path path = configuredRoot(value);
            BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class, NO_FOLLOW);
            if (!attributes.isDirectory() || !Files.isReadable(path)) {
                throw new BusinessException("目录不存在或不可读！");
            }
            return path;
        } catch (IOException | SecurityException e) {
            throw new BusinessException("目录不存在或不可读！");
        }
    }

    /** Creates only the configured system-default path, one checked segment at a time. */
    public static Path prepareDefaultRoot(String value) {
        Path root = configuredRoot(value);
        try {
            createDirectoryTree(root);
            return requireUsableRoot(root, true);
        } catch (IOException | SecurityException e) {
            throw unavailableRoot();
        }
    }

    /** Custom administrator paths must already exist and are never auto-created. */
    public static Path requireUsableRoot(String value) {
        try {
            return requireUsableRoot(configuredRoot(value), true);
        } catch (IOException | SecurityException e) {
            throw unavailableRoot();
        }
    }

    public static Path requireRootForAccess(String value) {
        try {
            return requireUsableRoot(configuredRoot(value), false);
        } catch (IOException | SecurityException e) {
            throw unavailableRoot();
        }
    }

    public static String requireObjectKey(String value) {
        return requireRelativePath(value, false, "本地文件 key 非法！");
    }

    public static String requirePrefix(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        boolean trailingSlash = value.endsWith("/");
        String candidate = trailingSlash ? value.substring(0, value.length() - 1) : value;
        String normalized = requireRelativePath(candidate, false, "本地文件目录非法！");
        return trailingSlash ? normalized + "/" : normalized;
    }

    public static Path resolveExistingFile(Path root, String objectKey) {
        String key = requireObjectKey(objectKey);
        try {
            Path candidate = contained(root, key);
            requireCheckedComponents(root, candidate);
            BasicFileAttributes attributes = Files.readAttributes(candidate, BasicFileAttributes.class, NO_FOLLOW);
            if (!attributes.isRegularFile() || attributes.isSymbolicLink() || attributes.isOther()) {
                throw new IOException("not a regular file");
            }
            return requireStableRealPath(root, candidate);
        } catch (IOException | SecurityException e) {
            throw new StorageProviderException(StorageProviderException.Code.NOT_FOUND, "文件不存在");
        }
    }

    public static Path resolveExistingDirectory(Path root, String prefix) {
        String normalizedPrefix = requirePrefix(prefix);
        String relative = normalizedPrefix.endsWith("/")
                ? normalizedPrefix.substring(0, normalizedPrefix.length() - 1)
                : normalizedPrefix;
        try {
            Path candidate = relative.isEmpty() ? root : contained(root, relative);
            requireCheckedComponents(root, candidate);
            BasicFileAttributes attributes = Files.readAttributes(candidate, BasicFileAttributes.class, NO_FOLLOW);
            if (!attributes.isDirectory() || attributes.isSymbolicLink() || attributes.isOther()) {
                throw new IOException("not a directory");
            }
            return requireStableRealPath(root, candidate);
        } catch (IOException | SecurityException e) {
            throw new StorageProviderException(StorageProviderException.Code.NOT_FOUND, "目录不存在");
        }
    }

    public static Path prepareWriteTarget(Path root, String objectKey) {
        String key = requireObjectKey(objectKey);
        try {
            Path target = contained(root, key);
            Path parent = target.getParent();
            if (parent == null) {
                throw new IOException("missing parent");
            }
            createDirectoryTree(root, parent);
            requireCheckedComponents(root, parent);
            requireStableRealPath(root, parent);
            if (Files.exists(target, NO_FOLLOW)) {
                throw new StorageProviderException(StorageProviderException.Code.CONFLICT, "文件已存在");
            }
            return target;
        } catch (StorageProviderException e) {
            throw e;
        } catch (IOException | SecurityException e) {
            throw new StorageProviderException(StorageProviderException.Code.UNAVAILABLE, "本地存储写入失败");
        }
    }

    public static void requireSafeWriteParent(Path root, Path target) {
        try {
            Path normalizedRoot = root.toAbsolutePath().normalize();
            Path normalizedTarget = target.toAbsolutePath().normalize();
            if (!normalizedTarget.startsWith(normalizedRoot) || normalizedTarget.equals(normalizedRoot)) {
                throw new IOException("outside root");
            }
            Path parent = normalizedTarget.getParent();
            if (parent == null) {
                throw new IOException("missing parent");
            }
            requireCheckedComponents(normalizedRoot, parent);
            requireStableRealPath(normalizedRoot, parent);
        } catch (IOException | SecurityException e) {
            throw new StorageProviderException(StorageProviderException.Code.UNAVAILABLE, "本地存储写入失败");
        }
    }

    public static String requireRelativePath(String value, boolean allowEmpty, String message) {
        if (value == null || value.indexOf('\u0000') >= 0 || value.indexOf('\\') >= 0
                || value.startsWith("/") || DRIVE_PREFIX.matcher(value).matches()
                || PERCENT_ENCODING.matcher(value).find()) {
            throw new BusinessException(message);
        }
        if (value.isEmpty()) {
            if (allowEmpty) {
                return "";
            }
            throw new BusinessException(message);
        }
        requireValidUtf8(value, message);
        String[] segments = value.split("/", -1);
        if (segments.length > MAX_DEPTH) {
            throw new BusinessException(message);
        }
        for (String segment : segments) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)
                    || segment.indexOf(':') >= 0 || segment.chars().anyMatch(Character::isISOControl)
                    || utf8Length(segment) > MAX_SEGMENT_UTF8_BYTES) {
                throw new BusinessException(message);
            }
        }
        try {
            Path candidate = Path.of(value);
            if (candidate.isAbsolute() || candidate.normalize().startsWith("..")) {
                throw new BusinessException(message);
            }
        } catch (InvalidPathException e) {
            throw new BusinessException(message);
        }
        return value;
    }

    private static Path configuredRoot(String value) {
        String text = StrUtil.trimToNull(value);
        if (text == null || text.indexOf('\u0000') >= 0) {
            throw new BusinessException("本地存储根目录不能为空！");
        }
        try {
            Path path = Path.of(text);
            if (!path.isAbsolute()) {
                throw new BusinessException("本地存储根目录必须是绝对路径！");
            }
            return path.toAbsolutePath().normalize();
        } catch (InvalidPathException | SecurityException e) {
            throw new BusinessException("本地存储根目录格式非法！");
        }
    }

    private static Path requireUsableRoot(Path root, boolean probeWrite) throws IOException {
        requireCheckedComponents(root.getRoot(), root);
        BasicFileAttributes attributes = Files.readAttributes(root, BasicFileAttributes.class, NO_FOLLOW);
        if (!attributes.isDirectory() || attributes.isSymbolicLink() || attributes.isOther()
                || !Files.isReadable(root) || !Files.isWritable(root)) {
            throw new IOException("unusable root");
        }
        Path stableRoot = requireStableRealPath(root, root);
        if (probeWrite) {
            probeWrite(stableRoot);
        }
        return stableRoot;
    }

    private static void probeWrite(Path root) throws IOException {
        Path probe = root.resolve(".panda-storage-probe-" + UUID.randomUUID());
        OpenOption[] options = {
                StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE,
                LinkOption.NOFOLLOW_LINKS
        };
        try {
            try (var channel = Files.newByteChannel(probe, options)) {
                channel.write(ByteBuffer.wrap(new byte[]{1}));
            }
        } finally {
            Files.deleteIfExists(probe);
        }
    }

    private static Path contained(Path root, String relative) throws IOException {
        Path candidate = root.resolve(relative).normalize();
        if (!candidate.startsWith(root) || candidate.equals(root)) {
            throw new IOException("outside root");
        }
        return candidate;
    }

    private static void createDirectoryTree(Path target) throws IOException {
        Path root = target.getRoot();
        if (root == null || !Files.isDirectory(root, NO_FOLLOW)) {
            throw new IOException("invalid filesystem root");
        }
        createDirectoryTree(root, target);
    }

    private static void createDirectoryTree(Path trustedRoot, Path target) throws IOException {
        if (trustedRoot == null || target == null || !target.startsWith(trustedRoot)) {
            throw new IOException("outside root");
        }
        Path current = trustedRoot;
        Path relative = trustedRoot.relativize(target);
        for (Path segment : relative) {
            current = current.resolve(segment);
            if (!Files.exists(current, NO_FOLLOW)) {
                Files.createDirectory(current);
            }
            BasicFileAttributes attributes = Files.readAttributes(current, BasicFileAttributes.class, NO_FOLLOW);
            if (!attributes.isDirectory() || attributes.isSymbolicLink() || attributes.isOther()) {
                throw new IOException("unsafe directory component");
            }
        }
    }

    private static void requireCheckedComponents(Path trustedRoot, Path target) throws IOException {
        if (trustedRoot == null || target == null || !target.startsWith(trustedRoot)) {
            throw new IOException("outside root");
        }
        Path current = trustedRoot;
        Path relative = trustedRoot.relativize(target);
        for (Path segment : relative) {
            current = current.resolve(segment);
            BasicFileAttributes attributes = Files.readAttributes(current, BasicFileAttributes.class, NO_FOLLOW);
            if (attributes.isSymbolicLink() || attributes.isOther()) {
                throw new IOException("unsafe path component");
            }
        }
    }

    private static Path requireStableRealPath(Path root, Path candidate) throws IOException {
        Path realRoot = root.toRealPath();
        Path realCandidate = candidate.toRealPath();
        if (!realCandidate.startsWith(realRoot) || !realCandidate.equals(candidate.toAbsolutePath().normalize())) {
            throw new IOException("real path escaped root");
        }
        return realCandidate;
    }

    private static BusinessException unavailableRoot() {
        return new BusinessException("本地存储根目录不可用，请确认目录存在且可读写！");
    }

    private static void requireValidUtf8(String value, String message) {
        try {
            ByteBuffer encoded = StandardCharsets.UTF_8.newEncoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .encode(CharBuffer.wrap(value));
            if (encoded.remaining() > MAX_KEY_UTF8_BYTES) {
                throw new BusinessException(message);
            }
        } catch (CharacterCodingException e) {
            throw new BusinessException(message);
        }
    }

    private static int utf8Length(String value) {
        return value.getBytes(StandardCharsets.UTF_8).length;
    }
}