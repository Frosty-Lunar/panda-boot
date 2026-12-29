package com.panda.service.impl;

import com.panda.file.application.service.impl.FileUploadServiceImpl;
import cn.idev.excel.FastExcel;
import com.panda.common.exception.BusinessException;
import com.panda.file.domain.dto.file.FileUploadDTO;
import com.panda.file.domain.vo.file.FileUploadVO;
import com.panda.file.application.service.ActiveStorageService;
import com.panda.file.application.storage.ObjectStorageConfigAccessor;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.application.port.StorageProvider;
import com.panda.file.application.storage.StorageProviderRegistry;
import com.panda.file.domain.storage.StorageWriteRequest;
import com.panda.file.domain.storage.StorageWriteResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileUploadServiceImplTest {

    @Mock
    private ActiveStorageService activeStorageService;

    @Mock
    private StorageProviderRegistry storageProviderRegistry;

    @Mock
    private StorageProvider storageProvider;

    @Mock
    private ObjectStorageConfigAccessor objectStorageConfigAccessor;

    private FileUploadServiceImpl fileUploadService;

    @BeforeEach
    void setUp() {
        fileUploadService = new FileUploadServiceImpl(
                activeStorageService, storageProviderRegistry, objectStorageConfigAccessor);
    }

    @Test
    void uploadsOnlyToTheServerSelectedActiveStorage() {
        ObjectStorageRuntimeConfig config = runtimeConfig(31L, "primary", "S3_COMPATIBLE");
        stubActiveStorage(config, "https://primary.example.com/upload/default/file.txt");

        FileUploadVO result = fileUploadService.uploadFile(uploadDto("file.txt", "hello"));

        assertEquals(31L, result.getStorageConfigId());
        assertEquals("primary", result.getStorageConfigName());
        assertEquals("S3_COMPATIBLE", result.getStorageType());
        assertEquals("https://primary.example.com/upload/default/file.txt", result.getUrl());
        verify(storageProvider).putObject(eq(config), any(StorageWriteRequest.class));
        verify(objectStorageConfigAccessor).updateHealthSuccess(config);
    }

    @Test
    void reportsFailureWithoutFallingBackToAnotherStorage() {
        ObjectStorageRuntimeConfig config = runtimeConfig(31L, "primary", "S3_COMPATIBLE");
        when(activeStorageService.getActiveStorage()).thenReturn(config);
        when(storageProviderRegistry.require("S3_COMPATIBLE")).thenReturn(storageProvider);
        when(storageProvider.putObject(eq(config), any(StorageWriteRequest.class)))
                .thenThrow(new RuntimeException("primary unavailable"));

        assertThrows(BusinessException.class, () -> fileUploadService.uploadFile(uploadDto("file.txt", "hello")));

        verify(storageProvider).putObject(eq(config), any(StorageWriteRequest.class));
        verify(objectStorageConfigAccessor).updateHealthFailure(eq(config), any(String.class));
        verify(objectStorageConfigAccessor, never()).updateHealthSuccess(config);
    }

    @Test
    void uploadKeepsSuccessfulObjectWhenHealthStatusUpdateFails() {
        ObjectStorageRuntimeConfig config = runtimeConfig(31L, "primary", "S3_COMPATIBLE");
        stubActiveStorage(config, "https://primary.example.com/upload/default/file.txt");
        doThrow(new BusinessException("health persistence unavailable"))
                .when(objectStorageConfigAccessor).updateHealthSuccess(config);

        FileUploadVO result = fileUploadService.uploadFile(uploadDto("file.txt", "hello"));

        assertEquals(31L, result.getStorageConfigId());
        assertEquals("https://primary.example.com/upload/default/file.txt", result.getUrl());
        verify(objectStorageConfigAccessor).updateHealthSuccess(config);
        verify(objectStorageConfigAccessor, never()).updateHealthFailure(eq(config), any(String.class));
    }

    @Test
    void uploadClosesValidationAndProviderInputStreams() {
        ObjectStorageRuntimeConfig config = runtimeConfig(31L, "primary", "S3_COMPATIBLE");
        stubActiveStorage(config, "https://primary.example.com/upload/default/file.txt");
        TrackingMultipartFile file = new TrackingMultipartFile("file.txt", "text/plain", "hello".getBytes());
        FileUploadDTO dto = new FileUploadDTO();
        dto.setDirectory("default");
        dto.setFile(file);

        fileUploadService.uploadFile(dto);

        assertEquals(2, file.openedStreams().size());
        assertTrue(file.openedStreams().stream().allMatch(TrackingInputStream::isClosed));
    }

    @Test
    void uploadRejectsDirectoryAndContentTypeMismatchBeforeSelectingStorage() {
        FileUploadDTO dto = new FileUploadDTO();
        dto.setDirectory("avatar");
        dto.setFile(new MockMultipartFile("file", "report.pdf", "application/pdf", "content".getBytes()));

        assertThrows(BusinessException.class, () -> fileUploadService.uploadFile(dto));

        verifyNoInteractions(activeStorageService, storageProviderRegistry, storageProvider, objectStorageConfigAccessor);
    }

    @Test
    void uploadBuildsManagedS3ObjectKeyUsingOnlyApprovedDirectoryAndExtension() {
        ObjectStorageRuntimeConfig config = runtimeConfig(33L, "primary", "S3_COMPATIBLE");
        stubActiveStorage(config, "https://primary.example.com/upload/avatar/file.webp");

        FileUploadVO result = fileUploadService.uploadFile(uploadDto("avatar.WEBP", "application/octet-stream", "avatar", webpHeader()));

        ArgumentCaptor<StorageWriteRequest> requestCaptor = ArgumentCaptor.forClass(StorageWriteRequest.class);
        verify(storageProvider).putObject(eq(config), requestCaptor.capture());
        StorageWriteRequest request = requestCaptor.getValue();
        assertTrue(request.objectKey().matches("upload/avatar/\\d{6}/[a-f0-9]{32}\\.webp"));
        assertEquals("inline", request.contentDisposition());
        assertEquals("image/webp", request.contentType());
        assertEquals(33L, result.getStorageConfigId());
        assertEquals("image/webp", result.getContentType());
    }

    @Test
    void uploadAcceptsAValidFastExcelWorkbook() throws Exception {
        ObjectStorageRuntimeConfig config = runtimeConfig(34L, "primary", "S3_COMPATIBLE");
        stubActiveStorage(config, "https://primary.example.com/upload/default/users.xlsx");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        FastExcel.write(output).sheet("数据").doWrite(List.of(List.of("用户名"), List.of("tester")));

        FileUploadVO result = fileUploadService.uploadFile(uploadDto("users.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "default", output.toByteArray()));

        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", result.getContentType());
        verify(storageProvider).putObject(eq(config), any(StorageWriteRequest.class));
    }

    @Test
    void uploadRejectsSpoofedImageContentBeforeSelectingStorage() {
        FileUploadDTO dto = new FileUploadDTO();
        dto.setDirectory("avatar");
        dto.setFile(new MockMultipartFile("file", "avatar.png", "image/png", "<html>not an image</html>".getBytes()));

        assertThrows(BusinessException.class, () -> fileUploadService.uploadFile(dto));

        verifyNoInteractions(activeStorageService, storageProviderRegistry, storageProvider, objectStorageConfigAccessor);
    }

    @Test
    void uploadRejectsEmptyFileBeforeSelectingActiveStorage() {
        FileUploadDTO dto = new FileUploadDTO();
        dto.setFile(new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]));

        assertThrows(BusinessException.class, () -> fileUploadService.uploadFile(dto));

        verifyNoInteractions(activeStorageService, storageProviderRegistry, storageProvider, objectStorageConfigAccessor);
    }

    private void stubActiveStorage(ObjectStorageRuntimeConfig config, String publicUrl) {
        when(activeStorageService.getActiveStorage()).thenReturn(config);
        when(storageProviderRegistry.require(config.getStorageType())).thenReturn(storageProvider);
        when(storageProvider.putObject(eq(config), any(StorageWriteRequest.class)))
                .thenReturn(new StorageWriteResult(publicUrl));
    }

    private static FileUploadDTO uploadDto(String originalFilename, String content) {
        return uploadDto(originalFilename, "text/plain", "default", content);
    }

    private static FileUploadDTO uploadDto(String originalFilename, String contentType, String directory, String content) {
        return uploadDto(originalFilename, contentType, directory, content.getBytes());
    }

    private static FileUploadDTO uploadDto(String originalFilename, String contentType, String directory, byte[] content) {
        FileUploadDTO dto = new FileUploadDTO();
        dto.setDirectory(directory);
        dto.setFile(new MockMultipartFile("file", originalFilename, contentType, content));
        return dto;
    }

    private static byte[] webpHeader() {
        return new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '};
    }

    private static final class TrackingMultipartFile implements MultipartFile {

        private final String originalFilename;
        private final String contentType;
        private final byte[] content;
        private final List<TrackingInputStream> openedStreams = new ArrayList<>();

        private TrackingMultipartFile(String originalFilename, String contentType, byte[] content) {
            this.originalFilename = originalFilename;
            this.contentType = contentType;
            this.content = content;
        }

        @Override
        public String getName() { return "file"; }

        @Override
        public String getOriginalFilename() { return originalFilename; }

        @Override
        public String getContentType() { return contentType; }

        @Override
        public boolean isEmpty() { return content.length == 0; }

        @Override
        public long getSize() { return content.length; }

        @Override
        public byte[] getBytes() { return content.clone(); }

        @Override
        public InputStream getInputStream() {
            TrackingInputStream inputStream = new TrackingInputStream(content);
            openedStreams.add(inputStream);
            return inputStream;
        }

        @Override
        public void transferTo(File destination) throws IOException {
            throw new UnsupportedOperationException("not required by this test");
        }

        private List<TrackingInputStream> openedStreams() { return openedStreams; }
    }

    private static final class TrackingInputStream extends ByteArrayInputStream {

        private boolean closed;

        private TrackingInputStream(byte[] content) { super(content); }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }

        private boolean isClosed() { return closed; }
    }

    private static ObjectStorageRuntimeConfig runtimeConfig(Long id, String name, String storageType) {
        return ObjectStorageRuntimeConfig.builder()
                .id(id)
                .name(name)
                .storageType(storageType)
                .endpoint("https://oss.example.com")
                .region("us-east-1")
                .accessKeyId("access-key")
                .accessKeySecret("secret")
                .bucketName("bucket")
                .pathPrefix("upload")
                .publicBaseUrl("https://primary.example.com")
                .pathStyleAccessEnabled(true)
                .priority(10)
                .status(ObjectStorageRuntimeConfig.STATUS_ENABLED)
                .active(true)
                .healthStatus(ObjectStorageRuntimeConfig.HEALTH_AVAILABLE)
                .failureCount(0)
                .build();
    }
}
