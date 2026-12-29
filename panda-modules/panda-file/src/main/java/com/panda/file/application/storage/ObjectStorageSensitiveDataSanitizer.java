package com.panda.file.application.storage;

import cn.hutool.core.util.StrUtil;

import java.util.regex.Pattern;

/**
 * 对象存储异常消息的敏感信息脱敏工具。
 */
public final class ObjectStorageSensitiveDataSanitizer {

    private static final Pattern URL_QUERY_PATTERN = Pattern.compile("(https?://[^\\s?#]+)\\?[^\\s#]*", Pattern.CASE_INSENSITIVE);
    private static final Pattern SENSITIVE_ERROR_VALUE_PATTERN = Pattern.compile(
            "(?i)(accessKeySecret|secretAccessKey|secret|token|password|credential|signature)\\s*(?:=|:)\\s*(?:\"[^\"]*\"|'[^']*'|\\S+)"
    );

    private ObjectStorageSensitiveDataSanitizer() {
    }

    public static String redact(String message) {
        if (StrUtil.isBlank(message)) {
            return message;
        }
        String withoutUrlQuery = URL_QUERY_PATTERN.matcher(message).replaceAll("$1");
        return SENSITIVE_ERROR_VALUE_PATTERN.matcher(withoutUrlQuery).replaceAll("$1=***");
    }
}
