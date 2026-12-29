package com.panda.api.log;

/** Authentication ingress. Raw tokens are intentionally not part of this contract. */
public interface LoginLogRecorder {
    void recordLoginFailure(String username, String message,
                            String clientIp, String userAgent);

    void recordPermissionDenied(String userId, String username, String realName,
                                String permission, String requestUri, String requestMethod,
                                String clientIp, String userAgent);
}
