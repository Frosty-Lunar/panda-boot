package com.panda.file.storage;

import com.panda.file.storage.ObjectStorageRuntimeConfig;
import com.panda.file.storage.StorageProvider;

public record FileCenterStreamResource(ObjectStorageRuntimeConfig config, StorageProvider provider,
                                       String objectKey, String fileName, long contentLength, String contentType) {
}
