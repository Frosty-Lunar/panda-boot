package com.panda.file.infrastructure.storage.local;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Registers the local filesystem storage provider. */
@Configuration(proxyBeanMethods = false)
public class FileStorageLocalConfiguration {

    @Bean
    LocalFilesystemStorageProvider localFilesystemStorageProvider() {
        return new LocalFilesystemStorageProvider();
    }
}
