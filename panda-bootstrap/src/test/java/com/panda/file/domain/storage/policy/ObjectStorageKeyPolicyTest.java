package com.panda.file.domain.storage.policy;

import com.panda.file.domain.storage.policy.ObjectStorageKeyPolicy;
import com.panda.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ObjectStorageKeyPolicyTest {

    @Test
    void normalizesSafeConfiguredPrefixAndManagedObjectKey() {
        assertEquals("panda-vben/upload", ObjectStorageKeyPolicy.normalizePathPrefix(" /panda-vben/upload/ "));
        assertEquals("panda-vben/upload/avatar/202608/file.webp",
                ObjectStorageKeyPolicy.requireManagedObjectKey("panda-vben/upload", "/panda-vben/upload/avatar/202608/file.webp"));
    }

    @Test
    void rejectsTraversalEncodingAndKeysOutsideConfiguredPrefix() {
        assertThrows(BusinessException.class,
                () -> ObjectStorageKeyPolicy.normalizePathPrefix("uploads/../private"));
        assertThrows(BusinessException.class,
                () -> ObjectStorageKeyPolicy.requireManagedObjectKey("uploads", "uploads/../private/secret.txt"));
        assertThrows(BusinessException.class,
                () -> ObjectStorageKeyPolicy.requireManagedObjectKey("uploads", "uploads%2fprivate/secret.txt"));
        assertThrows(BusinessException.class,
                () -> ObjectStorageKeyPolicy.requireManagedObjectKey("uploads", "private/secret.txt"));
    }

    @Test
    void findManagedObjectKeyDoesNotPropagateInvalidInput() {
        assertTrue(ObjectStorageKeyPolicy.findManagedObjectKey("uploads", "../secret.txt").isEmpty());
    }
}
