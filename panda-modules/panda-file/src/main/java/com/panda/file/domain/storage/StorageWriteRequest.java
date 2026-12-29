package com.panda.file.domain.storage;

import java.io.InputStream;

public record StorageWriteRequest(String objectKey, InputStream inputStream, long contentLength,
                                  String contentType, String contentDisposition) {
}