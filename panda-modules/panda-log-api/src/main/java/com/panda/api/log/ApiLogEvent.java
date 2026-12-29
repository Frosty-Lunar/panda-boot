package com.panda.api.log;

import java.time.LocalDateTime;

/** Immutable persisted snapshot. Never carries a raw access or refresh token. */
public record ApiLogEvent(
        Long id,
        Long creator,
        LocalDateTime createTime,
        Long updater,
        LocalDateTime updateTime,
        String traceId,
        Long userId,
        String username,
        String realName,
        String apiName,
        String apiDescription,
        String requestMethod,
        String requestUrl,
        String requestParams,
        String requestBody,
        String requestHeaders,
        String responseBody,
        Integer responseStatus,
        String responseHeaders,
        String clientIp,
        String userAgent,
        String browser,
        String os,
        LocalDateTime startTime,
        LocalDateTime endTime,
        Long duration,
        Integer success,
        String errorMessage
) implements LogEvent {
    @Override
    public LogType type() {
        return LogType.API;
    }
}
