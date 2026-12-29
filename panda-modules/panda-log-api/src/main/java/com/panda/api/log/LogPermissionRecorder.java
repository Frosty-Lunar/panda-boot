package com.panda.api.log;

/** Compatibility bridge for authentication-domain permission-denial audit records. */
@FunctionalInterface
public interface LogPermissionRecorder {
    void denied(String userId, String username, String realName,
                String permission, String requestUri, String requestMethod, String clientIp, String userAgent);
}
