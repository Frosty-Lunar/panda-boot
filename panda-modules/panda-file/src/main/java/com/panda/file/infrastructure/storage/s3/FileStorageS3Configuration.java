package com.panda.file.infrastructure.storage.s3;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Registers the S3 provider and its SDK helpers. */
@Configuration(proxyBeanMethods = false)
public class FileStorageS3Configuration {

    @Bean
    ObjectStorageSecretService plainObjectStorageSecretService() {
        return new PlainObjectStorageSecretService();
    }

    @Bean
    ObjectStorageSelector objectStorageSelector() {
        return new ObjectStorageSelector();
    }

    @Bean
    ObjectStorageClientFactory objectStorageClientFactory(ObjectStorageSecretService secretService) {
        return new ObjectStorageClientFactory(secretService);
    }

    @Bean
    S3CompatibleStorageProvider s3CompatibleStorageProvider(ObjectStorageClientFactory clientFactory,
                                                            ObjectStorageSelector selector) {
        return new S3CompatibleStorageProvider(clientFactory, selector);
    }
}
