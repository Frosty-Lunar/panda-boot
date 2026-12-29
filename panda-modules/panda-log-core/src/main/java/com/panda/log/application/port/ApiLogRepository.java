package com.panda.log.application.port;

import com.panda.api.log.ApiLogEvent;
import com.panda.api.log.ApiLogQuery;
import com.panda.api.log.ApiLogStats;
import com.panda.api.log.LogPage;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ApiLogRepository {
    LogPage<ApiLogEvent> findApiLogs(ApiLogQuery query);

    Optional<ApiLogEvent> findApiLog(long id);

    List<ApiLogEvent> exportApiLogs(ApiLogQuery query, int limit);

    boolean deleteApiLogs(List<Long> ids);

    boolean clearApiLogs();

    int cleanApiLogs(LocalDateTime cutoff);

    ApiLogStats apiStats(LocalDateTime todayStart, LocalDateTime tomorrowStart);
}
