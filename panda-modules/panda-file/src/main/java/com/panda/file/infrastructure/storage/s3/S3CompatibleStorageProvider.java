package com.panda.file.infrastructure.storage.s3;

import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.util.UUID;
import com.panda.file.domain.storage.FileCenterBrowseResult;
import com.panda.file.domain.storage.FileCenterObjectContent;
import com.panda.file.domain.storage.FileCenterObjectMetadata;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;
import com.panda.file.domain.storage.StorageDirectory;
import com.panda.file.domain.storage.StorageObject;
import com.panda.file.application.port.StorageProvider;
import com.panda.file.application.port.StorageProviderException;
import com.panda.file.domain.storage.StorageWriteRequest;
import com.panda.file.domain.storage.StorageWriteResult;

/**
 * The only storage provider that knows AWS SDK types. It supports ordinary S3 and S3-compatible APIs.
 */
@RequiredArgsConstructor
public class S3CompatibleStorageProvider implements StorageProvider {

    private static final String HEALTH_CHECK_PREFIX = "__panda_health_check";

    private final ObjectStorageClientFactory objectStorageClientFactory;
    private final ObjectStorageSelector objectStorageSelector;

    @Override
    public String storageType() {
        return ObjectStorageRuntimeConfig.STORAGE_TYPE_S3_COMPATIBLE;
    }

    @Override
    public StorageWriteResult putObject(ObjectStorageRuntimeConfig config, StorageWriteRequest request) {
        try (var lease = objectStorageClientFactory.acquire(config)) {
            S3Client client = lease.client();
            client.putObject(PutObjectRequest.builder()
                            .bucket(config.getBucketName())
                            .key(request.objectKey())
                            .contentLength(request.contentLength())
                            .contentType(request.contentType())
                            .contentDisposition(request.contentDisposition())
                            .build(),
                    RequestBody.fromInputStream(request.inputStream(), request.contentLength()));
            return new StorageWriteResult(objectStorageSelector.buildObjectUrl(config, request.objectKey()));
        } catch (RuntimeException e) {
            throw translate(e, "S3 存储写入失败");
        }
    }

    @Override
    public void checkHealth(ObjectStorageRuntimeConfig config) {
        try (var lease = objectStorageClientFactory.acquire(config)) {
            S3Client client = lease.client();
            try {
                client.headBucket(HeadBucketRequest.builder().bucket(config.getBucketName()).build());
            } catch (S3Exception exception) {
                if (!supportsObjectProbe(exception)) {
                    throw exception;
                }
                String probeKey = HEALTH_CHECK_PREFIX + "/" + UUID.randomUUID() + ".txt";
                client.putObject(PutObjectRequest.builder()
                                .bucket(config.getBucketName())
                                .key(probeKey)
                                .contentType("text/plain")
                                .build(),
                        RequestBody.fromString("health-check"));
                client.deleteObject(DeleteObjectRequest.builder().bucket(config.getBucketName()).key(probeKey).build());
            }
        } catch (RuntimeException e) {
            throw translate(e, "S3 存储不可用");
        }
    }

    @Override
    public FileCenterBrowseResult listObjects(ObjectStorageRuntimeConfig config, String prefix,
                                              String continuationToken, int pageSize) {
        try (var lease = objectStorageClientFactory.acquire(config)) {
            S3Client client = lease.client();
            ListObjectsV2Response response = client.listObjectsV2(ListObjectsV2Request.builder()
                    .bucket(config.getBucketName())
                    .prefix(prefix)
                    .delimiter("/")
                    .continuationToken(continuationToken)
                    .maxKeys(pageSize)
                    .build());
            return new FileCenterBrowseResult(
                    response.commonPrefixes().stream().map(item -> new StorageDirectory(item.prefix())).toList(),
                    response.contents().stream().map(item -> new StorageObject(item.key(), item.size(),
                            item.lastModified(), item.eTag(), item.storageClassAsString())).toList(),
                    response.nextContinuationToken(), Boolean.TRUE.equals(response.isTruncated()));
        } catch (RuntimeException e) {
            throw translate(e, "S3 对象列表读取失败");
        }
    }

    @Override
    public FileCenterObjectMetadata headObject(ObjectStorageRuntimeConfig config, String objectKey) {
        try (var lease = objectStorageClientFactory.acquire(config)) {
            S3Client client = lease.client();
            HeadObjectResponse response = client.headObject(HeadObjectRequest.builder()
                    .bucket(config.getBucketName()).key(objectKey).build());
            return new FileCenterObjectMetadata(objectKey, response.contentLength(), response.contentType(), response.eTag());
        } catch (RuntimeException e) {
            throw translate(e, "S3 对象信息读取失败");
        }
    }

    @Override
    public FileCenterObjectContent openObject(ObjectStorageRuntimeConfig config, String objectKey) {
        ObjectStorageClientFactory.Lease lease = null;
        try {
            lease = objectStorageClientFactory.acquire(config);
            ResponseInputStream<GetObjectResponse> inputStream = lease.client().getObject(GetObjectRequest.builder()
                    .bucket(config.getBucketName()).key(objectKey).build());
            return new FileCenterObjectContent(inputStream, lease);
        } catch (RuntimeException e) {
            if (lease != null) {
                lease.close();
            }
            throw translate(e, "S3 对象读取失败");
        }
    }

    private static boolean supportsObjectProbe(S3Exception exception) {
        int status = exception.statusCode();
        return status == 400 || status == 403 || status == 405 || status == 501;
    }

    private static StorageProviderException translate(RuntimeException exception, String message) {
        if (exception instanceof StorageProviderException providerException) {
            return providerException;
        }
        if (exception instanceof S3Exception s3Exception) {
            if (s3Exception.statusCode() == 404) {
                return new StorageProviderException(StorageProviderException.Code.NOT_FOUND, "文件不存在");
            }
            if (s3Exception.statusCode() == 401 || s3Exception.statusCode() == 403) {
                return new StorageProviderException(StorageProviderException.Code.FORBIDDEN, message);
            }
        }
        return new StorageProviderException(StorageProviderException.Code.UNAVAILABLE, message);
    }
}