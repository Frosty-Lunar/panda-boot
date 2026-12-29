package com.panda.log.application.port;

import com.panda.api.log.LoginLogEvent;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface LoginSessionLogRepository extends LogEventStore {
    Optional<LoginLogEvent> findLatestOpenLoginLog(String fingerprint);

    boolean hasOpenLoginLog(Long userId, String fingerprint);

    int reconcileOpenLoginLogs(Long userId, List<String> activeFingerprints, LocalDateTime logoutTime, String message);

    int closeLoginLog(long id, LocalDateTime logoutTime, Long duration, String message, Long updater);
}
