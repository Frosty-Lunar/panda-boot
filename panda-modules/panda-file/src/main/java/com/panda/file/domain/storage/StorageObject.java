package com.panda.file.domain.storage;

import java.time.Instant;

public record StorageObject(String key, long size, Instant lastModified, String etag, String storageClass) {
}