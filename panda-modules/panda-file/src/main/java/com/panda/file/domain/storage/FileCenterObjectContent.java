package com.panda.file.domain.storage;

import java.io.InputStream;

public record FileCenterObjectContent(InputStream inputStream, AutoCloseable owner) implements AutoCloseable {
    public FileCenterObjectContent(InputStream inputStream) {
        this(inputStream, () -> { });
    }

    @Override
    public void close() throws Exception {
        try {
            inputStream.close();
        } finally {
            owner.close();
        }
    }
}