package com.panda.file.application.port;

/**
 * Kept as a source-compatible name for existing callers. New services use StorageProvider.
 */
@Deprecated(forRemoval = false)
public interface ObjectStorageBrowser extends StorageProvider {
}