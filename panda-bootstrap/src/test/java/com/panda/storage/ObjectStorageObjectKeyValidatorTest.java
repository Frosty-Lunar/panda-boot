package com.panda.storage;

import com.panda.file.application.storage.ObjectStorageObjectKeyValidator;
import com.panda.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ObjectStorageObjectKeyValidatorTest {

    @Test
    void acceptsOpaqueSpecialUtf8KeysWithoutPathOrUrlNormalization() {
        String key = "目录/../ spaced/%?#\\文件.txt";

        assertEquals(key, ObjectStorageObjectKeyValidator.requireObjectKey(key));
        assertEquals("", ObjectStorageObjectKeyValidator.requirePrefix(""));
        assertEquals("目录/../ spaced/%?#\\", ObjectStorageObjectKeyValidator.requireCombinedPrefix(
                "目录/../ ", "spaced/%?#\\"));
    }

    @Test
    void rejectsEmptyOversizedAndUnpairedSurrogateKeys() {
        assertThrows(BusinessException.class, () -> ObjectStorageObjectKeyValidator.requireObjectKey(""));
        assertThrows(BusinessException.class,
                () -> ObjectStorageObjectKeyValidator.requireObjectKey("界".repeat(342)));
        assertThrows(BusinessException.class,
                () -> ObjectStorageObjectKeyValidator.requireObjectKey("bad\uD800key"));
    }

    @Test
    void acceptsTheExactS3Utf8ByteLimit() {
        String key = "界".repeat(341) + "a";

        assertEquals(1024, key.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
        assertEquals(key, ObjectStorageObjectKeyValidator.requireObjectKey(key));
    }
}
