package com.panda.api.log;

import java.time.LocalDateTime;

/** Immutable persisted snapshot. Never carries a raw access or refresh token. */
public record LoginLogEvent(
        Long id,
        Long creator,
        LocalDateTime createTime,
        Long updater,
        LocalDateTime updateTime,
        Long userId,
        String username,
        String realName,
        String loginIp,
        String loginLocation,
        String browser,
        String os,
        String userAgent,
        Integer loginType,
        Integer loginStatus,
        String loginMessage,
        String logoutMessage,
        String tokenFingerprint,
        LocalDateTime loginTime,
        LocalDateTime logoutTime,
        Long duration
) implements LogEvent {
    @Override
    public LogType type() {
        return LogType.LOGIN;
    }
}
