package com.panda.file.infrastructure.storage.s3;

import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;
import java.util.LinkedHashMap;
import com.panda.file.domain.storage.policy.ObjectStorageEndpointPolicy;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;

/**
 * 对象存储客户端工厂。
 */
@RequiredArgsConstructor
public class ObjectStorageClientFactory implements AutoCloseable {

    private static final String DEFAULT_REGION = "us-east-1";

    private static final int MAX_CACHED_CLIENTS = 32;

    private final ObjectStorageSecretService objectStorageSecretService;
    private final LinkedHashMap<Long, Entry> clients = new LinkedHashMap<>(16, 0.75f, true);
    private boolean closed;

    // 仅客户端构建参数参与复用判断，诊断信息不包含凭据。
    private record Settings(String endpoint, String region, String accessKey, String secret, boolean pathStyle) {
        static Settings from(ObjectStorageRuntimeConfig config) {
            return new Settings(config.getEndpoint(), StrUtil.blankToDefault(config.getRegion(), DEFAULT_REGION),
                    config.getAccessKeyId(), config.getAccessKeySecret(), Boolean.TRUE.equals(config.getPathStyleAccessEnabled()));
        }

        @Override
        public String toString() {
            return "S3 client settings";
        }
    }

    private static final class Entry {
        final Settings settings;
        final S3Client client;
        int borrowers;
        boolean retired;

        Entry(Settings settings, S3Client client) {
            this.settings = settings;
            this.client = client;
        }

        void retire() {
            retired = true;
            if (borrowers == 0) {
                client.close();
            }
        }
    }

    public final class Lease implements AutoCloseable {
        private final Entry entry;
        private boolean released;

        private Lease(Entry entry) {
            this.entry = entry;
            entry.borrowers++;
        }

        public S3Client client() {
            return entry.client;
        }

        @Override
        public void close() {
            synchronized (ObjectStorageClientFactory.this) {
                if (!released) {
                    released = true;
                    if (--entry.borrowers == 0 && entry.retired) {
                        entry.client.close();
                    }
                }
            }
        }
    }

    public synchronized Lease acquire(ObjectStorageRuntimeConfig config) {
        if (closed) {
            throw new IllegalStateException("S3 client factory is closed");
        }
        validateClientConfig(config);
        Long id = config.getId();
        Settings settings = Settings.from(config);
        Entry entry = clients.get(id);
        if (entry == null || !entry.settings.equals(settings)) {
            Entry replacement = new Entry(settings, createClient(config));
            if (id == null) {
                // 未保存的探测配置仅在本次请求内使用。
                replacement.retired = true;
            } else {
                clients.put(id, replacement);
                if (entry != null) {
                    entry.retire();
                }
                if (clients.size() > MAX_CACHED_CLIENTS) {
                    clients.pollFirstEntry().getValue().retire();
                }
            }
            entry = replacement;
        }
        return new Lease(entry);
    }

    @Override
    public synchronized void close() {
        closed = true;
        clients.values().forEach(Entry::retire);
        clients.clear();
    }

    public S3Client createClient(ObjectStorageRuntimeConfig config) {
        validateClientConfig(config);
        return applyCommonOptions(S3Client.builder(), config)
                .httpClientBuilder(UrlConnectionHttpClient.builder())
                .build();
    }

    private S3ClientBuilder applyCommonOptions(S3ClientBuilder builder, ObjectStorageRuntimeConfig config) {
        builder.region(storageRegion(config))
                .credentialsProvider(credentialsProvider(config))
                .serviceConfiguration(s3Configuration(config));
        if (StrUtil.isNotBlank(config.getEndpoint())) {
            builder.endpointOverride(URI.create(ObjectStorageEndpointPolicy.normalizeEndpoint(config.getEndpoint())));
        }
        return builder;
    }

    private Region storageRegion(ObjectStorageRuntimeConfig config) {
        return Region.of(StrUtil.blankToDefault(config.getRegion(), DEFAULT_REGION));
    }

    private S3Configuration s3Configuration(ObjectStorageRuntimeConfig config) {
        return S3Configuration.builder()
                .pathStyleAccessEnabled(Boolean.TRUE.equals(config.getPathStyleAccessEnabled()))
                .build();
    }

    private AwsCredentialsProvider credentialsProvider(ObjectStorageRuntimeConfig config) {
        String secret = objectStorageSecretService.resolveSecret(config.getAccessKeySecret());
        return StaticCredentialsProvider.create(AwsBasicCredentials.create(config.getAccessKeyId(), secret));
    }

    private void validateClientConfig(ObjectStorageRuntimeConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("对象存储配置不能为空");
        }
        if (StrUtil.isBlank(config.getEndpoint())) {
            throw new IllegalArgumentException("对象存储 endpoint 不能为空");
        }
        if (StrUtil.isBlank(config.getBucketName())) {
            throw new IllegalArgumentException("对象存储 bucket 不能为空");
        }
        if (StrUtil.isBlank(config.getAccessKeyId()) || StrUtil.isBlank(config.getAccessKeySecret())) {
            throw new IllegalArgumentException("对象存储访问凭据不能为空");
        }
    }
}
