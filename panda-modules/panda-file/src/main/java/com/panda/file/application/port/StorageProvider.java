package com.panda.file.application.port;

import com.panda.file.domain.storage.FileCenterBrowseResult;
import com.panda.file.domain.storage.FileCenterObjectContent;
import com.panda.file.domain.storage.FileCenterObjectMetadata;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.domain.storage.StorageWriteRequest;
import com.panda.file.domain.storage.StorageWriteResult;

/**
 * Provider-neutral storage boundary. Provider implementations alone may depend on vendor SDK types.
 */
public interface StorageProvider {

    String storageType();

    default boolean supports(String candidateStorageType) {
        return storageType().equals(candidateStorageType);
    }

    StorageWriteResult putObject(ObjectStorageRuntimeConfig config, StorageWriteRequest request);

    void checkHealth(ObjectStorageRuntimeConfig config);

    FileCenterBrowseResult listObjects(ObjectStorageRuntimeConfig config, String prefix,
                                       String continuationToken, int pageSize);

    FileCenterObjectMetadata headObject(ObjectStorageRuntimeConfig config, String objectKey);

    FileCenterObjectContent openObject(ObjectStorageRuntimeConfig config, String objectKey);
}