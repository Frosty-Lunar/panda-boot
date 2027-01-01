package com.panda.system.infrastructure.persistence.repository;

import com.panda.system.domain.repository.DashboardAnalyticsRepository;
import com.panda.system.domain.vo.dashboard.AnalysisOverviewStatsVO;
import com.panda.system.infrastructure.persistence.mapper.dashboard.DashboardAnalyticsMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 仪表盘分析聚合查询仓储实现。
 */
@Repository
public class DashboardAnalyticsRepositoryImpl implements DashboardAnalyticsRepository {

    private final DashboardAnalyticsMapper mapper;

    public DashboardAnalyticsRepositoryImpl(DashboardAnalyticsMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public AnalysisOverviewStatsVO selectOverviewStats(LocalDateTime todayStart, LocalDateTime tomorrowStart,
                                                       Integer publishedStatus) {
        return mapper.selectOverviewStats(todayStart, tomorrowStart, publishedStatus);
    }
}
