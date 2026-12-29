package com.panda.file.domain.storage;

public record FileCenterObjectMetadata(String objectKey, long contentLength, String contentType, String etag) {
}
