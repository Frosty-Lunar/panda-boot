package com.panda.api.log;

public record ApiLogStats(long totalCount, long successCount, long failCount,
                          long avgDuration, long todayCount, double todaySuccessRate) {
}
