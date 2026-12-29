package com.panda.file.storage;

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