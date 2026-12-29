package com.panda.file.infrastructure.storage.s3;

import com.panda.file.infrastructure.storage.s3.S3CompatibleStorageProvider;
import com.panda.file.infrastructure.storage.s3.ObjectStorageSelector;
import com.panda.file.infrastructure.storage.s3.ObjectStorageClientFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.CommonPrefix;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.io.ByteArrayInputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.panda.file.domain.storage.FileCenterBrowseResult;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;

@ExtendWith(MockitoExtension.class)
class S3CompatibleStorageProviderTest {

    private final ObjectStorageClientFactory objectStorageClientFactory =
            spy(new ObjectStorageClientFactory(new PlainObjectStorageSecretService()));

    @Mock
    private S3Client s3Client;

    @Mock
    private ObjectStorageSelector objectStorageSelector;

    @Test
    void credentialRotationAndShutdownWaitForDownloadToClose() throws Exception {
        var config = ObjectStorageRuntimeConfig.builder().id(1L).bucketName("bucket")
                .endpoint("https://s3.example.com").accessKeyId("id").accessKeySecret("old").build();
        S3Client replacement = mock(S3Client.class);
        doReturn(s3Client, replacement).when(objectStorageClientFactory).createClient(config);

        when(s3Client.getObject(any(GetObjectRequest.class))).thenReturn(new ResponseInputStream<>(
                GetObjectResponse.builder().build(), new ByteArrayInputStream(new byte[]{42})));
        var provider = new S3CompatibleStorageProvider(objectStorageClientFactory, objectStorageSelector);
        var download = provider.openObject(config, "object");
        try (var same = objectStorageClientFactory.acquire(config)) {
            assertSame(s3Client, same.client());
        }
        config.setAccessKeySecret("new");
        try (var current = objectStorageClientFactory.acquire(config)) {
            assertSame(replacement, current.client());
            verify(s3Client, never()).close();
            assertEquals(42, download.inputStream().read());
            download.close();
            verify(s3Client).close();
            objectStorageClientFactory.close();
            verify(replacement, never()).close();
        }
        verify(replacement).close();
    }

    @Test
    void sendsTheExactBucketPrefixTokenAndDelimiterAndClosesTheClient() {
        ObjectStorageRuntimeConfig config = ObjectStorageRuntimeConfig.builder()
                .endpoint("https://s3.example.com").accessKeyId("test").accessKeySecret("test")
                .bucketName("server-selected-bucket")
                .build();
        String prefix = "目录/../ a%?#\\";
        doReturn(s3Client).when(objectStorageClientFactory).createClient(config);
        when(s3Client.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(ListObjectsV2Response.builder()
                .commonPrefixes(CommonPrefix.builder().prefix(prefix + "nested/").build())
                .contents(S3Object.builder().key(prefix + "file.txt").size(1L).build())
                .nextContinuationToken("next opaque+/=")
                .isTruncated(true)
                .build());
        S3CompatibleStorageProvider provider = new S3CompatibleStorageProvider(
                objectStorageClientFactory, objectStorageSelector);

        FileCenterBrowseResult result = provider.listObjects(config, prefix, "provider opaque+/=", 50);

        ArgumentCaptor<ListObjectsV2Request> requestCaptor = ArgumentCaptor.forClass(ListObjectsV2Request.class);
        verify(s3Client).listObjectsV2(requestCaptor.capture());
        ListObjectsV2Request request = requestCaptor.getValue();
        assertEquals("server-selected-bucket", request.bucket());
        assertEquals(prefix, request.prefix());
        assertEquals("provider opaque+/=", request.continuationToken());
        assertEquals("/", request.delimiter());
        assertEquals(50, request.maxKeys());
        assertTrue(result.truncated());
        assertEquals("next opaque+/=", result.nextContinuationToken());
        assertEquals(prefix + "file.txt", result.objects().getFirst().key());
        verify(s3Client).close();
    }
}
