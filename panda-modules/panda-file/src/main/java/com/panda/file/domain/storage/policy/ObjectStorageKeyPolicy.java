package com.panda.file.domain.storage.policy;

import cn.hutool.core.util.StrUtil;
import com.panda.common.exception.BusinessException;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 对象存储受管对象键策略。
 *
 * <p>所有由管理端读、删、签名的对象必须位于配置的路径前缀之下，
 * 防止请求参数借由 {@code ../}、反斜杠或编码路径访问 bucket 中的非业务对象。</p>
 */
public final class ObjectStorageKeyPolicy {

    public static final String DEFAULT_PATH_PREFIX = "upload";

    private static final Pattern SAFE_SEGMENT = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

    private ObjectStorageKeyPolicy() {
    }

    public static String normalizePathPrefix(String pathPrefix) {
        return normalizeRelativePath(StrUtil.blankToDefault(pathPrefix, DEFAULT_PATH_PREFIX), "对象存储路径前缀非法");
    }

    public static String requireManagedObjectKey(String pathPrefix, String objectKey) {
        String normalizedPrefix = normalizePathPrefix(pathPrefix);
        String normalizedObjectKey = normalizeRelativePath(objectKey, "文件对象键非法");
        if (!hasPrefix(normalizedObjectKey, normalizedPrefix)) {
            throw new BusinessException("文件不属于当前对象存储目录");
        }
        return normalizedObjectKey;
    }

    public static Optional<String> findManagedObjectKey(String pathPrefix, String objectKey) {
        try {
            return Optional.of(requireManagedObjectKey(pathPrefix, objectKey));
        } catch (BusinessException ignored) {
            return Optional.empty();
        }
    }

    public static String normalizeRelativePath(String value, String errorMessage) {
        String text = StrUtil.trimToNull(value);
        if (text == null || text.indexOf('\\') >= 0 || text.indexOf('%') >= 0
                || text.indexOf('?') >= 0 || text.indexOf('#') >= 0) {
            throw new BusinessException(errorMessage);
        }

        String normalized = text.replaceAll("^/+|/+$", "");
        if (StrUtil.isBlank(normalized) || normalized.contains("//")) {
            throw new BusinessException(errorMessage);
        }

        String[] segments = normalized.split("/", -1);
        for (String segment : segments) {
            if (!SAFE_SEGMENT.matcher(segment).matches()) {
                throw new BusinessException(errorMessage);
            }
        }
        return normalized;
    }

    private static boolean hasPrefix(String objectKey, String pathPrefix) {
        return objectKey.startsWith(pathPrefix + "/");
    }
}
