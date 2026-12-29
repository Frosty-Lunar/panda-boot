package com.panda.file.application.port;

/**
 * Stable, provider-neutral failures. Messages intentionally never contain physical paths,
 * credentials, endpoint details, or vendor exception payloads.
 */
public class StorageProviderException extends RuntimeException {

    public enum Code {
        NOT_FOUND,
        INVALID_CONFIG,
        FORBIDDEN,
        CONFLICT,
        UNAVAILABLE,
        IO_ERROR
    }

    private final Code code;

    public StorageProviderException(Code code, String message) {
        super(message);
        this.code = code;
    }

    public Code getCode() {
        return code;
    }
}