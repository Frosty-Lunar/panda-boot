package com.panda.log.application.port;

import com.panda.api.log.LogPage;
import com.panda.api.log.LoginLogEvent;
import com.panda.api.log.LoginLogQuery;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface LoginLogRepository {
    LogPage<LoginLogEvent> findLoginLogs(LoginLogQuery query);

    Optional<LoginLogEvent> findLoginLog(long id);

    List<LoginLogEvent> findLoginLogsByIds(List<Long> ids);

    List<LoginLogEvent> exportLoginLogs(LoginLogQuery query, int limit);

    boolean deleteLoginLogs(List<Long> ids);

    int cleanLoginLogs(LocalDateTime cutoff);
}
