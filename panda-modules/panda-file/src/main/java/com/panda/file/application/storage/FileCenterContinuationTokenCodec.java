package com.panda.file.application.storage;

import com.panda.common.exception.BusinessException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Wraps a provider cursor with its OSS/directory/search scope while keeping the HTTP token opaque.
 */
public final class FileCenterContinuationTokenCodec {

    private static final int VERSION = 1;
    private static final int MAX_FIELD_BYTES = 16_384;

    private FileCenterContinuationTokenCodec() {
    }

    public static String encode(Long storageId, String directory, String namePrefix, String providerToken) {
        if (providerToken == null || providerToken.isEmpty()) {
            return null;
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (DataOutputStream output = new DataOutputStream(bytes)) {
                output.writeInt(VERSION);
                output.writeLong(storageId);
                writeString(output, directory);
                writeString(output, namePrefix == null ? "" : namePrefix);
                writeString(output, providerToken);
            }
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("无法编码对象存储游标", e);
        }
    }

    public static String decode(String encodedToken, Long storageId, String directory, String namePrefix) {
        if (encodedToken == null || encodedToken.isBlank()) {
            return null;
        }
        try {
            byte[] bytes = Base64.getUrlDecoder().decode(encodedToken);
            try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes))) {
                int version = input.readInt();
                long tokenStorageId = input.readLong();
                String tokenDirectory = readString(input);
                String tokenNamePrefix = readString(input);
                String providerToken = readString(input);
                if (version != VERSION || input.available() != 0
                        || tokenStorageId != storageId
                        || !tokenDirectory.equals(directory)
                        || !tokenNamePrefix.equals(namePrefix == null ? "" : namePrefix)
                        || providerToken.isEmpty()) {
                    throw invalidToken();
                }
                return providerToken;
            }
        } catch (IllegalArgumentException | IOException e) {
            throw invalidToken();
        }
    }

    private static void writeString(DataOutputStream output, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_FIELD_BYTES) {
            throw new BusinessException("continuationToken 过长！");
        }
        output.writeInt(bytes.length);
        output.write(bytes);
    }

    private static String readString(DataInputStream input) throws IOException {
        int length = input.readInt();
        if (length < 0 || length > MAX_FIELD_BYTES || length > input.available()) {
            throw invalidToken();
        }
        return new String(input.readNBytes(length), StandardCharsets.UTF_8);
    }

    private static BusinessException invalidToken() {
        return new BusinessException("continuationToken 无效或与当前 OSS/目录不匹配！");
    }
}
