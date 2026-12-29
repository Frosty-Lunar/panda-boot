package com.panda.log.store.mysql;

import com.panda.api.log.ApiLogStats;
import lombok.Data;

@Data
public class ApiLogStatsRow {
    private Long totalCount;
    private Long successCount;
    private Long failCount;
    private Long avgDuration;
    private Long todayCount;
    private Double todaySuccessRate;

    public ApiLogStats snapshot() {
        return new ApiLogStats(zero(totalCount), zero(successCount), zero(failCount), zero(avgDuration),
                zero(todayCount), todaySuccessRate == null ? 0.0 : todaySuccessRate);
    }

    private static long zero(Long value) { return value == null ? 0L : value; }
}
