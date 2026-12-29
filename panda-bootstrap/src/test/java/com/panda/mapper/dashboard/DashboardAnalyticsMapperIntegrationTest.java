package com.panda.mapper.dashboard;

import com.panda.system.infrastructure.persistence.mapper.dashboard.DashboardAnalyticsMapper;
import com.panda.system.domain.vo.dashboard.AnalysisOverviewStatsVO;
import com.panda.log.store.mysql.MysqlLogAnalyticsMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "db-scheduler.enabled=false"
})
class DashboardAnalyticsMapperIntegrationTest {

    @Autowired
    private DashboardAnalyticsMapper dashboardAnalyticsMapper;
    @Autowired
    private MysqlLogAnalyticsMapper logAnalyticsMapper;

    @Test
    void overviewAggregateMapsEveryAliasedColumn() {
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();

        AnalysisOverviewStatsVO stats = dashboardAnalyticsMapper.selectOverviewStats(
                todayStart, todayStart.plusDays(1), 1);
        MysqlLogAnalyticsMapper.OverviewRow logs = logAnalyticsMapper.overview(todayStart, todayStart.plusDays(1));
        assertNotNull(logs);

        assertNotNull(stats);
        assertNotNull(stats.getUserTotal());
        assertNotNull(stats.getUserToday());
        assertNotNull(logs.getVisitTotal());
        assertNotNull(logs.getVisitToday());
        assertNotNull(logs.getLoginTotal());
        assertNotNull(logs.getLoginToday());
        assertNotNull(stats.getAnnouncementTotal());
        assertNotNull(stats.getAnnouncementToday());
    }
}