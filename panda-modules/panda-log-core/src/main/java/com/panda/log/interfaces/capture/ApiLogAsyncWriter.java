package com.panda.log.interfaces.capture;

import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.http.useragent.UserAgent;
import cn.hutool.http.useragent.UserAgentUtil;
import com.panda.api.log.ApiLog;
import com.panda.api.log.ApiLogEvent;
import com.panda.api.log.LogEventPublisher;
import com.panda.api.log.LogPermissionRecorder;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import java.time.LocalDateTime;
import java.util.*;

/** Sanitizes and freezes request data before the immutable event enters the bounded log queue. */
@Slf4j
@Component
public class ApiLogAsyncWriter {
    private static final int MAX_PAYLOAD_LENGTH = 8_192;
    private static final String REDACTED_VALUE = "***";
    private static final String REQUEST_FAILURE_MESSAGE = "请求处理失败";
    private static final Set<String> SENSITIVE_HEADER_NAMES = Set.of(
            "authorization", "proxy-authorization", "cookie", "set-cookie", "x-api-key", "x-auth-token", "x-trace-source");
    private static final Set<String> DEFAULT_SENSITIVE_FIELDS = Set.of(
            "password", "pwd", "token", "access_token", "accesstoken", "refresh_token", "refreshtoken",
            "secret", "key", "apikey", "api_key", "authorization", "credential", "cookie", "session");
    private final LogEventPublisher publisher;
    private final ObjectProvider<LogPermissionRecorder> permissions;
    private final ObjectMapper objectMapper;

    public ApiLogAsyncWriter(LogEventPublisher publisher, ObjectProvider<LogPermissionRecorder> permissions,
                              ObjectMapper objectMapper) {
        this.publisher = publisher;
        this.permissions = permissions;
        this.objectMapper = objectMapper;
    }

    public void writeAsync(ApiLogContext context) {
        try {
            if (context.getApiLog() != null
                    || context.getMethod().getDeclaringClass().getSimpleName().endsWith("Controller")) {
                publisher.publish(buildLog(context));
            }
            if (context.getPermissionException() != null) {
                LogPermissionRecorder recorder = permissions.getIfAvailable();
                if (recorder != null) {
                    recorder.denied(context.getUserId(), context.getUsername(), context.getRealName(),
                            context.getPermissionException().getPermission(), context.getRequestUri(), context.getRequestMethod(),
                            context.getClientIp(), context.getUserAgent());
                }
            }
        } catch (RuntimeException failure) {
            log.warn("API审计快照采集失败: {}", failure.getClass().getSimpleName());
        }
    }

    private ApiLogEvent buildLog(ApiLogContext context) {
        Long userId = context.getUserId() == null ? null : Long.valueOf(context.getUserId());
        LocalDateTime now = LocalDateTime.now();
        String browser = null;
        String os = null;
        if (CharSequenceUtil.isNotBlank(context.getUserAgent())) {
            try {
                UserAgent agent = UserAgentUtil.parse(context.getUserAgent());
                browser = agent.getBrowser().getName() + " " + agent.getVersion();
                os = agent.getOs().getName();
            } catch (RuntimeException ignored) {
                // Keep safe metadata even if an untrusted User-Agent cannot be parsed.
            }
        }
        String apiName = context.getMethod().getDeclaringClass().getSimpleName() + "." + context.getMethod().getName();
        return new ApiLogEvent(null, userId, now, userId, now,
                bounded(context.getTraceId(), 64), userId, bounded(context.getUsername(), 30), bounded(context.getRealName(), 30),
                bounded(apiName, 100), bounded(getApiDescription(context), 200), bounded(context.getRequestMethod(), 10),
                bounded(buildRequestUrl(context), 500), getRequestParams(context), getRequestBody(context), getRequestHeaders(context),
                getResponseBody(context), context.getResponseStatus(), getResponseHeaders(context), bounded(context.getClientIp(), 50),
                bounded(context.getUserAgent(), 500), bounded(browser, 50), bounded(os, 50), context.getStartTime(), context.getEndTime(),
                context.getDurationMs(), context.isSuccess() ? 1 : 0, context.getException() == null ? null : REQUEST_FAILURE_MESSAGE);
    }

    private static String bounded(String value, int limit) {
        return value == null || value.length() <= limit ? value : value.substring(0, limit);
    }

    private String getApiDescription(ApiLogContext context) {
        if (context.getApiLog() != null && CharSequenceUtil.isNotBlank(context.getApiLog().value())) {
            return context.getApiLog().value();
        }
        Operation operation = context.getMethod().getAnnotation(Operation.class);
        if (operation != null && CharSequenceUtil.isNotBlank(operation.summary())) {
            return operation.summary();
        }
        return "API接口";
    }

    private String buildRequestUrl(ApiLogContext context) {
        // Query parameters are recorded separately after field-level redaction. Do not duplicate them in an
        // unstructured URL value, where credentials would be hard to reliably sanitize.
        String requestUrl = context.getRequestUrl();
        if (CharSequenceUtil.isBlank(requestUrl)) {
            return requestUrl;
        }
        int queryStart = requestUrl.indexOf('?');
        return queryStart < 0 ? requestUrl : requestUrl.substring(0, queryStart);
    }

    private String getRequestHeaders(ApiLogContext context) {
        if (context.getApiLog() == null || !context.getApiLog().recordRequestHeaders()) {
            return null;
        }
        return truncatePayload(sanitizeHeaders(context.getRequestHeaders()));
    }

    private String getResponseHeaders(ApiLogContext context) {
        if (context.getApiLog() == null || !context.getApiLog().recordResponseHeaders()) {
            return null;
        }
        return truncatePayload(sanitizeHeaders(context.getResponseHeaders()));
    }

    private String getRequestParams(ApiLogContext context) {
        try {
            if (context.getApiLog() != null && !context.getApiLog().recordRequestParams()) {
                return null;
            }
            Map<String, String[]> parameterMap = context.getRequestParameterMap();
            if (parameterMap == null || parameterMap.isEmpty()) {
                return null;
            }
            Map<String, Object> params = new HashMap<>();
            parameterMap.forEach((key, values) -> {
                if (values.length == 1) {
                    params.put(key, values[0]);
                } else {
                    params.put(key, Arrays.asList(values));
                }
            });
            return truncatePayload(desensitize(objectMapper.writeValueAsString(params), context.getApiLog()));
        } catch (Exception e) {
            log.debug("获取请求参数失败: {}", e.getClass().getSimpleName());
            return null;
        }
    }

    private String getRequestBody(ApiLogContext context) {
        try {
            if (context.getApiLog() != null && !context.getApiLog().recordRequestBody()) {
                return null;
            }
            Object[] args = context.getRequestArgs();
            if (args == null || args.length == 0) {
                return null;
            }
            List<Object> requestBodyList = new ArrayList<>();
            for (Object arg : args) {
                if (arg != null && !isFilterType(arg)) {
                    requestBodyList.add(arg);
                }
            }
            if (requestBodyList.isEmpty()) {
                return null;
            }
            String requestBodyJson = objectMapper.writeValueAsString(requestBodyList);
            return truncatePayload(desensitize(requestBodyJson, context.getApiLog()));
        } catch (Exception e) {
            log.debug("获取请求体失败: {}", e.getClass().getSimpleName());
            return null;
        }
    }

    private String getResponseBody(ApiLogContext context) {
        try {
            if (context.getApiLog() != null && !context.getApiLog().recordResponseBody()) {
                return null;
            }
            if (context.getResult() == null) {
                return null;
            }
            String responseJson = objectMapper.writeValueAsString(context.getResult());
            return truncatePayload(desensitize(responseJson, context.getApiLog()));
        } catch (Exception e) {
            log.debug("获取响应体失败: {}", e.getClass().getSimpleName());
            return null;
        }
    }

    /**
     * 长载荷截断，防止大响应体/大请求体在审计表中无上限膨胀
     */
    private String truncatePayload(String payload) {
        if (payload == null || payload.length() <= MAX_PAYLOAD_LENGTH) {
            return payload;
        }
        return payload.substring(0, MAX_PAYLOAD_LENGTH) + "...(截断，原始长度 " + payload.length() + ")";
    }

    private boolean isFilterType(Object obj) {
        return obj instanceof jakarta.servlet.ServletRequest
                || obj instanceof jakarta.servlet.ServletResponse
                || obj instanceof MultipartFile;
    }

    private String sanitizeHeaders(String headers) {
        if (CharSequenceUtil.isBlank(headers)) {
            return headers;
        }
        StringJoiner sanitized = new StringJoiner("\n");
        for (String line : headers.split("\r?\n")) {
            int separator = line.indexOf(':');
            if (separator <= 0) {
                sanitized.add(line);
                continue;
            }
            String name = line.substring(0, separator).trim();
            String value = isSensitiveHeader(name) ? REDACTED_VALUE : line.substring(separator + 1).trim();
            sanitized.add(name + ": " + value);
        }
        return sanitized.toString();
    }

    /**
     * Sanitizes a JSON payload structurally. A value is persisted only if it can be parsed and all
     * configured sensitive properties can be visited; malformed or non-JSON input is intentionally
     * discarded instead of being written back verbatim.
     */
    private String desensitize(String json, ApiLog apiLog) {
        if (CharSequenceUtil.isBlank(json)) {
            return json;
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root == null) {
                return null;
            }
            sanitizeJson(root, sensitiveFields(apiLog));
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            log.debug("日志载荷无法安全脱敏，已跳过记录: {}", e.getClass().getSimpleName());
            return null;
        }
    }

    private void sanitizeJson(JsonNode node, Set<String> sensitiveFields) {
        if (node.isObject()) {
            ObjectNode objectNode = (ObjectNode) node;
            for (Map.Entry<String, JsonNode> property : new ArrayList<>(objectNode.properties())) {
                if (sensitiveFields.contains(normalizeSensitiveField(property.getKey()))) {
                    objectNode.put(property.getKey(), REDACTED_VALUE);
                } else {
                    sanitizeJson(property.getValue(), sensitiveFields);
                }
            }
            return;
        }
        if (node.isArray()) {
            for (JsonNode element : node) {
                sanitizeJson(element, sensitiveFields);
            }
        }
    }

    private Set<String> sensitiveFields(ApiLog apiLog) {
        Set<String> fields = new HashSet<>();
        DEFAULT_SENSITIVE_FIELDS.forEach(field -> fields.add(normalizeSensitiveField(field)));
        if (apiLog != null) {
            for (String field : apiLog.sensitiveFields()) {
                if (CharSequenceUtil.isNotBlank(field)) {
                    fields.add(normalizeSensitiveField(field));
                }
            }
        }
        return fields;
    }

    private String normalizeSensitiveField(String field) {
        return field.trim().toLowerCase(Locale.ROOT).replace('-', '_');
    }

    private boolean isSensitiveHeader(String name) {
        return SENSITIVE_HEADER_NAMES.contains(name.toLowerCase(Locale.ROOT));
    }

}
