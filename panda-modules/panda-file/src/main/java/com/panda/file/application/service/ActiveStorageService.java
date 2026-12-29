package com.panda.file.application.service;

import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;

import java.util.Optional;

public interface ActiveStorageService {

    Optional<Long> findActiveStorageId();

    ObjectStorageRuntimeConfig getActiveStorage();

    boolean isActive(Long storageConfigId);

    void activate(Long storageConfigId);
}