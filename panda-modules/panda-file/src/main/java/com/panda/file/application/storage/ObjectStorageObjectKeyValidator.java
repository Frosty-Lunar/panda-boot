package com.panda.file.application.storage;

import com.panda.common.exception.BusinessException;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * S3 object key/prefix boundary. Keys are opaque UTF-8 identifiers, not local paths or URLs.
 */
public final class ObjectStorageObjectKeyValidator {

    public static final int MAX_UTF8_BYTES = 1024;

    private ObjectStorageObjectKeyValidator() {
    }

    public static String requireObjectKey(String objectKey) {
        if (objectKey == null || objectKey.isEmpty()) {
            throw new BusinessException("对象 key 不能为空！");
        }
        requireValidUtf8(objectKey, "对象 key");
        return objectKey;
    }

    public static String requirePrefix(String prefix) {
        if (prefix == null) {
            throw new BusinessException("对象前缀不能为空！");
        }
        requireValidUtf8(prefix, "对象前缀");
        return prefix;
    }

    public static String requireCombinedPrefix(String directory, String namePrefix) {
        String exactDirectory = requirePrefix(directory);
        String exactNamePrefix = namePrefix == null ? "" : requirePrefix(namePrefix);
        String combined = exactDirectory + exactNamePrefix;
        requireValidUtf8(combined, "查询前缀");
        return combined;
    }

    private static void requireValidUtf8(String value, String fieldName) {
        final ByteBuffer encoded;
        try {
            encoded = StandardCharsets.UTF_8.newEncoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .encode(CharBuffer.wrap(value));
        } catch (CharacterCodingException e) {
            throw new BusinessException(fieldName + "包含无法安全往返的 Unicode 字符！");
        }
        if (encoded.remaining() > MAX_UTF8_BYTES) {
            throw new BusinessException(fieldName + "不能超过 1024 个 UTF-8 字节！");
        }
    }
}
