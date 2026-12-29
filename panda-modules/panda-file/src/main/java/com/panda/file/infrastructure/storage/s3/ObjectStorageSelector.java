package com.panda.file.infrastructure.storage.s3;

import cn.hutool.core.util.StrUtil;

import java.net.URI;
import com.panda.file.domain.storage.policy.ObjectStorageEndpointPolicy;
import com.panda.file.domain.storage.policy.ObjectStorageKeyPolicy;
import com.panda.file.domain.storage.ObjectStorageRuntimeConfig;

/**
 * S3-compatible public URL construction. This adapter is used only by the S3 provider.
 */
public class ObjectStorageSelector {

    public String buildObjectUrl(ObjectStorageRuntimeConfig config, String objectKey) {
        String managedObjectKey = ObjectStorageKeyPolicy.requireManagedObjectKey(config.getPathPrefix(), objectKey);
        return appendObjectKey(publicBaseUrl(config), managedObjectKey);
    }

    private String publicBaseUrl(ObjectStorageRuntimeConfig config) {
        if (StrUtil.isNotBlank(config.getPublicBaseUrl())) {
            return ObjectStorageEndpointPolicy.normalizePublicBaseUrl(config.getPublicBaseUrl());
        }
        String normalizedEndpoint = ObjectStorageEndpointPolicy.normalizeEndpoint(config.getEndpoint());
        if (Boolean.TRUE.equals(config.getPathStyleAccessEnabled())) {
            return normalizedEndpoint + "/" + config.getBucketName();
        }
        URI uri = URI.create(normalizedEndpoint);
        String scheme = StrUtil.blankToDefault(uri.getScheme(), "https");
        String rawPath = StrUtil.nullToEmpty(uri.getRawPath());
        return scheme + "://" + config.getBucketName() + "." + uri.getRawAuthority() + rawPath;
    }

    private static String appendObjectKey(String baseUrl, String objectKey) {
        return baseUrl.replaceAll("/+$", "") + "/" + objectKey.replaceFirst("^/+", "");
    }
}