package com.panda.system.application.service.dashboard.impl;

import com.panda.system.domain.vo.dashboard.AnalysisDataVO;
import com.panda.system.domain.vo.dashboard.AnalysisDataVO.CardItem;
import com.panda.system.domain.vo.dashboard.AnalysisDataVO.OverviewData;
import com.panda.system.domain.vo.dashboard.AnalysisDataVO.PieItem;
import com.panda.system.domain.vo.dashboard.AnalysisDataVO.TrendsData;
import com.panda.system.domain.vo.dashboard.AnalysisOverviewStatsVO;
import com.panda.system.domain.vo.dashboard.WorkspaceDataVO;
import com.panda.system.domain.vo.monitor.SystemMonitorSummaryVO;
import com.panda.system.infrastructure.persistence.mapper.dashboard.DashboardAnalyticsMapper;
import com.panda.api.log.LogAnalytics;
import com.panda.api.log.LogPage;
import com.panda.api.log.LoginLogQueryApi;
import com.panda.api.log.LoginLogVO;
import com.panda.common.exception.BusinessException;
import com.panda.api.log.LogAnalyticsApi;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.monitor.SystemMonitorService;
import org.springframework.beans.factory.ObjectProvider;
import com.panda.system.application.service.dashboard.DashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;


/**
 * 仪表盘分析业务 Service 实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private static final int PUBLISHED_STATUS = 1;

    /** 工作台登录动态展示条数 */
    private static final int RECENT_LOGIN_LOG_SIZE = 5;

    private final DashboardAnalyticsMapper dashboardAnalyticsMapper;
    private final LogAnalyticsApi logAnalytics;
    private final SystemMonitorService systemMonitorService;
    private final ObjectProvider<LoginLogQueryApi> loginLogQueryProvider;

    @Override
    public AnalysisDataVO getAnalysisData() {
        return getAnalysisData(LocalDate.now());
    }

    AnalysisDataVO getAnalysisData(LocalDate today) {
        LocalDateTime todayStart = LocalDateTime.of(today, LocalTime.MIN);
        LocalDateTime tomorrowStart = todayStart.plusDays(1);
        LocalDateTime analyticsWindowStart = today.withDayOfMonth(1).minusMonths(11).atStartOfDay();
LogAnalytics logs = logAnalytics.analytics(todayStart, tomorrowStart, analyticsWindowStart);

        // 1. 顶栏四张真实统计卡：一次聚合查询，避免一次页面加载执行八次独立 COUNT。
        AnalysisOverviewStatsVO overviewStats = dashboardAnalyticsMapper.selectOverviewStats(
                todayStart, tomorrowStart, PUBLISHED_STATUS);
        OverviewData overview = OverviewData.builder()
                .user(cardItem(overviewStats == null ? null : overviewStats.getUserTotal(),
                        overviewStats == null ? null : overviewStats.getUserToday()))
                .visits(cardItem(logs.visitTotal(), logs.visitToday()))
                .logins(cardItem(logs.loginTotal(), logs.loginToday()))
                .announcements(cardItem(overviewStats == null ? null : overviewStats.getAnnouncementTotal(),
                        overviewStats == null ? null : overviewStats.getAnnouncementToday()))
                .build();

        // 2. 流量趋势走势（折线图）- 100% 真实今日时段统计（MyBatis-Flex QueryWrapper）
        List<LogAnalytics.HourlyCount> hourlyLogs = logs.hourly();
        List<Long> successData = new ArrayList<>(Collections.nCopies(24, 0L));
        List<Long> failedData = new ArrayList<>(Collections.nCopies(24, 0L));
        for (LogAnalytics.HourlyCount row : hourlyLogs) {
            Integer hour = row.hour();
            if (hour == null || hour < 0 || hour >= 24) {
                continue;
            }
            if (Integer.valueOf(1).equals(row.success())) {
                successData.set(hour, countOf(row.count()));
            } else {
                failedData.set(hour, countOf(row.count()));
            }
        }
        TrendsData trends = TrendsData.builder()
                .successData(successData)
                .failedData(failedData)
                .build();

        // 3. 近十二个月访问量：按年份和月份分组，空月份补零。
        List<LogAnalytics.Count> monthlyLogs = logs.monthly();
        List<AnalysisDataVO.TimeSeriesItem> monthlyVisits = buildMonthlyVisits(analyticsWindowStart, monthlyLogs);

        // 4. 近十二个月浏览器访问分布。
        List<LogAnalytics.Count> browserLogs = logs.browsers();
        long chrome = 0, firefox = 0, safari = 0, edge = 0, mobile = 0, other = 0;
        for (LogAnalytics.Count row : browserLogs) {
            long cnt = countOf(row.count());
            if (row.key() == null) {
                other += cnt;
                continue;
            }
            String browser = row.key().toLowerCase(Locale.ROOT);
            if (browser.contains("chrome")) chrome += cnt;
            else if (browser.contains("firefox")) firefox += cnt;
            else if (browser.contains("safari")) safari += cnt;
            else if (browser.contains("edge")) edge += cnt;
            else if (browser.contains("mobile") || browser.contains("wechat") || browser.contains("micromessenger")) mobile += cnt;
            else other += cnt;
        }
        List<PieItem> browserDistribution = Arrays.asList(
                new PieItem("Chrome", chrome),
                new PieItem("Firefox", firefox),
                new PieItem("Safari", safari),
                new PieItem("Edge", edge),
                new PieItem("Mobile/WeChat", mobile),
                new PieItem("Other", other)
        );

        // 5. 近十二个月 API 请求方法分布。
        List<LogAnalytics.Count> methodLogs = logs.methods();
        long get = 0, post = 0, put = 0, delete = 0;
        for (LogAnalytics.Count row : methodLogs) {
            if (row.key() == null) {
                continue;
            }
            long cnt = countOf(row.count());
            switch (row.key().toUpperCase(Locale.ROOT)) {
                case "GET" -> get += cnt;
                case "POST" -> post += cnt;
                case "PUT" -> put += cnt;
                case "DELETE" -> delete += cnt;
                default -> {
                }
            }
        }
        List<PieItem> requestMethodDistribution = new ArrayList<>();
        requestMethodDistribution.add(new PieItem("GET", get));
        requestMethodDistribution.add(new PieItem("POST", post));
        requestMethodDistribution.add(new PieItem("PUT", put));
        requestMethodDistribution.add(new PieItem("DELETE", delete));

        // 6. 近十二个月成功登录终端分布。
        List<LogAnalytics.Count> osLogs = logs.operatingSystems();
        long win = 0, mac = 0, linux = 0, android = 0, ios = 0, osOther = 0;
        for (LogAnalytics.Count row : osLogs) {
            long cnt = countOf(row.count());
            if (row.key() == null) {
                osOther += cnt;
                continue;
            }
            String os = row.key().toLowerCase(Locale.ROOT);
            if (os.contains("windows")) win += cnt;
            else if (os.contains("mac")) mac += cnt;
            else if (os.contains("linux")) linux += cnt;
            else if (os.contains("android")) android += cnt;
            else if (os.contains("ios") || os.contains("iphone") || os.contains("ipad")) ios += cnt;
            else osOther += cnt;
        }
        List<PieItem> loginPlatformDistribution = new ArrayList<>();
        loginPlatformDistribution.add(new PieItem("Windows", win));
        loginPlatformDistribution.add(new PieItem("macOS", mac));
        loginPlatformDistribution.add(new PieItem("Linux", linux));
        loginPlatformDistribution.add(new PieItem("Android", android));
        loginPlatformDistribution.add(new PieItem("iOS", ios));
        loginPlatformDistribution.add(new PieItem("Other", osOther));

        return AnalysisDataVO.builder()
                .overview(overview)
                .trends(trends)
                .monthlyVisits(monthlyVisits)
                .browserDistribution(browserDistribution)
                .requestMethodDistribution(requestMethodDistribution)
                .loginPlatformDistribution(loginPlatformDistribution)
                .build();
    }

    private static List<AnalysisDataVO.TimeSeriesItem> buildMonthlyVisits(
            LocalDateTime windowStart, List<LogAnalytics.Count> monthlyLogs) {
        java.util.Map<String, Long> valuesByPeriod = monthlyLogs.stream()
                .filter(row -> row.key() != null)
                .collect(java.util.stream.Collectors.toMap(
                        LogAnalytics.Count::key,
                        row -> countOf(row.count()),
                        Long::sum
                ));
        YearMonth firstMonth = YearMonth.from(windowStart);
        List<AnalysisDataVO.TimeSeriesItem> result = new ArrayList<>(12);
        for (int index = 0; index < 12; index++) {
            String period = firstMonth.plusMonths(index).toString();
            result.add(new AnalysisDataVO.TimeSeriesItem(period, valuesByPeriod.getOrDefault(period, 0L)));
        }
        return result;
    }

    private static CardItem cardItem(Long totalValue, Long value) {
        return CardItem.builder()
                .totalValue(countOf(totalValue))
                .value(countOf(value))
                .build();
    }

    private static long countOf(Long count) {
        return count == null ? 0L : count;
    }

    // ==================== 工作台聚合数据 ====================

    @Override
    public WorkspaceDataVO getWorkspaceData() {
        return WorkspaceDataVO.builder()
                .loginLogs(loadMyRecentLoginLogs())
                .systemInfo(loadSystemSummary())
                .build();
    }

    /**
     * 当前管理员最近五条登录记录，与 /auth/login-logs 的数据口径完全一致
     * （仅本人记录）。日志组件未启用或查询失败时返回空列表。
     */
    private List<LoginLogVO> loadMyRecentLoginLogs() {
        LoginLogQueryApi query = loginLogQueryProvider.getIfAvailable();
        if (query == null) {
            return Collections.emptyList();
        }
        try {
            LogPage<LoginLogVO> page = query.findByUser(StpSystem.getLoginIdAsLong(), 1, RECENT_LOGIN_LOG_SIZE);
            return page.records();
        } catch (RuntimeException e) {
            log.warn("工作台加载登录动态失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 系统运行摘要。取数失败时返回 null，前端按缺省态渲染。
     */
    private SystemMonitorSummaryVO loadSystemSummary() {
        try {
            return systemMonitorService.getSystemSummary();
        } catch (RuntimeException e) {
            log.warn("工作台加载系统信息失败: {}", e.getMessage());
            return null;
        }
    }

}
