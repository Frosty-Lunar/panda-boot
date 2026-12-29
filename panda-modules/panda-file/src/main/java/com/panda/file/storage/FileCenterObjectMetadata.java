package com.panda.file.storage;

public record FileCenterObjectMetadata(String objectKey, long contentLength, String contentType, String etag) {
}
