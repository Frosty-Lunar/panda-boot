package com.panda.service.impl;

import com.panda.file.application.service.impl.FileCenterServiceImpl;
import com.panda.common.exception.BusinessException;
import com.panda.file.domain.dto.filecenter.FileCenterListObjectsDTO;
import com.panda.file.domain.dto.filecenter.FileCenterObjectRequestDTO;
import com.panda.file.domain.vo.filecenter.FileCenterObjectListVO;
import com.panda.file.domain.storage.FileCenterBrowseResult;
import com.panda.file.domain.storage.FileCenterObjectContent;
import com.panda.file.domain.storage.FileCenterObjectMetadata;
import com.panda.file.application.storage.FileCenterStreamResource;
import com.panda.file.application.storage.ObjectStorageConfigAccessor;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.domain.storage.StorageDirectory;
import com.panda.file.domain.storage.StorageObject;
import com.panda.file.application.port.StorageProvider;
import com.panda.file.application.storage.StorageProviderRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.s3.S3Client;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileCenterServiceImplTest {

    @Mock
    private ObjectStorageConfigAccessor objectStorageConfigAccessor;

    @Mock
    private StorageProvider storageProvider;

    @Mock
    private StorageProviderRegistry storageProviderRegistry;

    @Mock
    private S3Client s3Client;

    private FileCenterServiceImpl service;
    private ObjectStorageRuntimeConfig config;

    @BeforeEach
    void setUp() {
        service = new FileCenterServiceImpl(objectStorageConfigAccessor, storageProviderRegistry);
        config = ObjectStorageRuntimeConfig.builder()
                .id(7L)
                .name("primary")
                .storageType("S3_COMPATIBLE")
                .endpoint("https://oss.example.com")
                .bucketName("whole-bucket")
                .pathPrefix("panda-uploads/")
                .status(ObjectStorageRuntimeConfig.STATUS_ENABLED)
                .healthStatus(ObjectStorageRuntimeConfig.HEALTH_AVAILABLE)
                .build();
    }

    @Test
    void listsFromTheBucketRootWithoutApplyingTheUploadPathPrefix() {
        when(objectStorageConfigAccessor.getById(7L)).thenReturn(Optional.of(config));
        when(storageProviderRegistry.require("S3_COMPATIBLE")).thenReturn(storageProvider);
        when(storageProvider.listObjects(config, "", null, 100)).thenReturn(new FileCenterBrowseResult(
                List.of(new StorageDirectory("outside/")),
                List.of(new StorageObject("historical.txt", 5L, Instant.EPOCH, "etag", "STANDARD")),
                null,
                false));

        FileCenterObjectListVO result = service.listObjects(FileCenterListObjectsDTO.builder()
                .storageConfigId(7L)
                .directory("")
                .build());

        assertEquals("", result.getRoot());
        assertEquals("", result.getDirectory());
        assertEquals("outside/", result.getDirectories().getFirst().getPrefix());
        assertEquals("historical.txt", result.getObjects().getFirst().getKey());
        verify(storageProvider).listObjects(config, "", null, 100);
    }

    @Test
    void preservesTheExactOpaqueKeyWithinTheServerSelectedStorage() {
        String key = "目录/../ a%?#\\报告.pdf";
        when(objectStorageConfigAccessor.getById(7L)).thenReturn(Optional.of(config));
        when(storageProviderRegistry.require("S3_COMPATIBLE")).thenReturn(storageProvider);
        when(storageProvider.headObject(config, key))
                .thenReturn(new FileCenterObjectMetadata(key, 42L, "application/pdf", "etag"));

        FileCenterStreamResource resource = service.preparePreview(FileCenterObjectRequestDTO.builder()
                .storageConfigId(7L)
                .objectKey(key)
                .build());

        assertEquals(key, resource.objectKey());
        assertEquals(7L, resource.config().getId());
        verify(storageProvider).headObject(config, key);
    }

    @Test
    void rejectsDisabledStorageBeforeCallingTheProvider() {
        config.setStatus(1);
        when(objectStorageConfigAccessor.getById(7L)).thenReturn(Optional.of(config));

        assertThrows(BusinessException.class, () -> service.listObjects(FileCenterListObjectsDTO.builder()
                .storageConfigId(7L)
                .directory("")
                .build()));

        verify(storageProvider, never()).listObjects(config, "", null, 100);
    }

    @Test
    void streamsWithoutBufferingAndClosesTheObjectAndClient() throws Exception {
        byte[] bytes = "private payload".getBytes(StandardCharsets.UTF_8);
        FileCenterObjectContent content = new FileCenterObjectContent(new ByteArrayInputStream(bytes), s3Client);
        FileCenterStreamResource resource = new FileCenterStreamResource(
                config, storageProvider, "private.txt", "private.txt", bytes.length, "text/plain");
        when(storageProvider.openObject(config, "private.txt")).thenReturn(content);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        service.streamObject(resource, output);

        assertEquals("private payload", output.toString(StandardCharsets.UTF_8));
        verify(s3Client).close();
    }
}
