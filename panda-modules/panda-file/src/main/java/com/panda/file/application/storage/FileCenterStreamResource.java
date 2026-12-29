package com.panda.file.application.storage;

import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.application.port.StorageProvider;

public record FileCenterStreamResource(ObjectStorageRuntimeConfig config, StorageProvider provider,
                                       String objectKey, String fileName, long contentLength, String contentType) {
}
