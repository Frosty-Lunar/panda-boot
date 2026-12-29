package com.panda.file.domain.storage.policy;

import cn.hutool.core.util.StrUtil;

import java.net.URI;
import java.net.URISyntaxException;

/**
 * 对象存储服务地址约束。
 *
 * <p>该策略仅验证 URL 的结构，不阻止私有网络地址，因而仍支持内网部署的 MinIO 等 S3 兼容服务。
 * Endpoint 和公开访问地址均不允许嵌入用户信息、查询参数或片段，避免凭据泄露、签名语义漂移和 URL 拼接歧义。</p>
 */
public final class ObjectStorageEndpointPolicy {

    private ObjectStorageEndpointPolicy() {
    }

    public static String normalizeEndpoint(String endpoint) {
        return normalizeRequiredHttpUrl(endpoint, "对象存储 Endpoint");
    }

    public static String normalizePublicBaseUrl(String publicBaseUrl) {
        if (StrUtil.isBlank(publicBaseUrl)) {
            return null;
        }
        return normalizeRequiredHttpUrl(publicBaseUrl, "对象存储公开访问地址");
    }

    private static String normalizeRequiredHttpUrl(String value, String fieldName) {
        String text = StrUtil.trimToNull(value);
        if (text == null) {
            throw new IllegalArgumentException(fieldName + "不能为空！");
        }
        if (text.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(fieldName + "不能包含控制字符！");
        }

        final URI uri;
        try {
            uri = new URI(text);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(fieldName + "格式非法！", e);
        }

        String scheme = uri.getScheme();
        if (scheme == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException(fieldName + "仅支持 HTTP 或 HTTPS 协议！");
        }
        if (uri.getHost() == null || uri.getUserInfo() != null) {
            throw new IllegalArgumentException(fieldName + "必须包含主机且不能包含用户信息！");
        }
        if (uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(fieldName + "不能包含查询参数或片段！");
        }
        if (uri.getPort() == 0 || uri.getPort() > 65_535) {
            throw new IllegalArgumentException(fieldName + "端口非法！");
        }

        String normalized = uri.normalize().toString();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }
}
