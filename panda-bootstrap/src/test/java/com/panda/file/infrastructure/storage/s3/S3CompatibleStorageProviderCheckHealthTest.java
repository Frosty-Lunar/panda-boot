package com.panda.file.infrastructure.storage.s3;

import com.panda.file.infrastructure.storage.s3.S3CompatibleStorageProvider;
import com.panda.file.infrastructure.storage.s3.ObjectStorageSelector;
import com.panda.file.infrastructure.storage.s3.ObjectStorageClientFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.application.port.StorageProviderException;

/**
 * S3 兼容存储健康检测的协议级行为：headBucket 直通、403 降级探针、原始 SDK
 * 错误消息（可能携带密钥）不得外泄到异常消息。
 */
@ExtendWith(MockitoExtension.class)
class S3CompatibleStorageProviderCheckHealthTest {

    private final ObjectStorageClientFactory objectStorageClientFactory =
            spy(new ObjectStorageClientFactory(new PlainObjectStorageSecretService()));

    @Mock
    private ObjectStorageSelector objectStorageSelector;

    @Mock
    private S3Client s3Client;

    private S3CompatibleStorageProvider provider() {
        return new S3CompatibleStorageProvider(objectStorageClientFactory, objectStorageSelector);
    }

    @Test
    void headBucketSucceedsWithoutProbeObjects() {
        doReturn(s3Client).when(objectStorageClientFactory).createClient(any());
        ObjectStorageRuntimeConfig config = runtimeConfig();

        provider().checkHealth(config);

        verify(s3Client).headBucket(any(HeadBucketRequest.class));
        verify(s3Client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
        verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void headBucketForbiddenFallsBackToPutAndDeleteProbe() {
        doReturn(s3Client).when(objectStorageClientFactory).createClient(any());
        when(s3Client.headBucket(any(HeadBucketRequest.class))).thenThrow(s3Exception(403, "Forbidden"));
        ObjectStorageRuntimeConfig config = runtimeConfig();

        provider().checkHealth(config);

        verify(s3Client).putObject(any(PutObjectRequest.class), any(RequestBody.class));
        verify(s3Client).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void probeFailureIsTranslatedAndNeverLeaksRawSdkMessage() {
        doReturn(s3Client).when(objectStorageClientFactory).createClient(any());
        when(s3Client.headBucket(any(HeadBucketRequest.class))).thenThrow(s3Exception(403, "Forbidden"));
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenThrow(
                s3Exception(403, "connect failed secret: \"top secret\" token='raw-token' credential: leaked"));
        ObjectStorageRuntimeConfig config = runtimeConfig();

        StorageProviderException exception = assertThrows(StorageProviderException.class,
                () -> provider().checkHealth(config));

        assertEquals(StorageProviderException.Code.FORBIDDEN, exception.getCode());
        assertFalse(exception.getMessage().contains("top secret"));
        assertFalse(exception.getMessage().contains("raw-token"));
        assertFalse(exception.getMessage().contains("leaked"));
    }

    @Test
    void nonProbeHeadBucketFailureIsReportedUnavailable() {
        doReturn(s3Client).when(objectStorageClientFactory).createClient(any());
        when(s3Client.headBucket(any(HeadBucketRequest.class))).thenThrow(s3Exception(500, "InternalError"));
        ObjectStorageRuntimeConfig config = runtimeConfig();

        StorageProviderException exception = assertThrows(StorageProviderException.class,
                () -> provider().checkHealth(config));

        assertEquals(StorageProviderException.Code.UNAVAILABLE, exception.getCode());
        assertTrue(exception.getMessage().contains("不可用"));
    }

    private static S3Exception s3Exception(int statusCode, String message) {
        // 新版 SDK 的 Builder.build() 静态返回父类型 AwsServiceException，运行时仍是 S3Exception
        S3Exception.Builder builder = S3Exception.builder().message(message);
        builder.statusCode(statusCode);
        return (S3Exception) builder.build();
    }

    private static ObjectStorageRuntimeConfig runtimeConfig() {
        return ObjectStorageRuntimeConfig.builder()
                .id(1L)
                .name("primary")
                .storageType(ObjectStorageRuntimeConfig.STORAGE_TYPE_S3_COMPATIBLE)
                .endpoint("https://oss.example.com")
                .region("us-east-1")
                .accessKeyId("access-key")
                .accessKeySecret("secret")
                .bucketName("bucket")
                .pathPrefix("upload")
                .pathStyleAccessEnabled(true)
                .priority(10)
                .status(ObjectStorageRuntimeConfig.STATUS_ENABLED)
                .healthStatus(ObjectStorageRuntimeConfig.HEALTH_UNKNOWN)
                .failureCount(0)
                .build();
    }
}
