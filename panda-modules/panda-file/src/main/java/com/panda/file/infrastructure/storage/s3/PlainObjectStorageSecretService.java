package com.panda.file.infrastructure.storage.s3;

/**
 * 默认对象存储 Secret 服务。
 */
public class PlainObjectStorageSecretService implements ObjectStorageSecretService {

    @Override
    public String resolveSecret(String storedSecret) {
        return storedSecret;
    }
}
