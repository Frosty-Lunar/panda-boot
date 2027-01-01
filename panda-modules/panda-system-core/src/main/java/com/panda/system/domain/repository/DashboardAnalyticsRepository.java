package com.panda.system.domain.repository;

import com.panda.system.domain.vo.dashboard.AnalysisOverviewStatsVO;

import java.time.LocalDateTime;

/**
 * 仪表盘分析聚合查询仓储契约。
 */
public interface DashboardAnalyticsRepository {

    AnalysisOverviewStatsVO selectOverviewStats(LocalDateTime todayStart, LocalDateTime tomorrowStart,
                                                Integer publishedStatus);
}
