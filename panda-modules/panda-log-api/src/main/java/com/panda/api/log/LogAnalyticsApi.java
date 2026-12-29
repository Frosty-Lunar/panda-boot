package com.panda.api.log;

import java.time.LocalDateTime;

/** Dashboard analytics contract implemented by the log store. */
public interface LogAnalyticsApi {
    LogAnalytics analytics(LocalDateTime todayStart, LocalDateTime tomorrowStart, LocalDateTime windowStart);
}
