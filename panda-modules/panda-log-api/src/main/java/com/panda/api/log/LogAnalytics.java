package com.panda.api.log;

import java.util.List;

/** Database-only aggregates. User/announcement statistics remain in the system domain. */
public record LogAnalytics(
        long visitTotal, long visitToday, long loginTotal, long loginToday,
        List<HourlyCount> hourly, List<Count> monthly, List<Count> browsers,
        List<Count> methods, List<Count> operatingSystems) {
    public LogAnalytics {
        hourly = List.copyOf(hourly);
        monthly = List.copyOf(monthly);
        browsers = List.copyOf(browsers);
        methods = List.copyOf(methods);
        operatingSystems = List.copyOf(operatingSystems);
    }

    public record HourlyCount(Integer hour, Integer success, long count) { }
    public record Count(String key, long count) { }
}
