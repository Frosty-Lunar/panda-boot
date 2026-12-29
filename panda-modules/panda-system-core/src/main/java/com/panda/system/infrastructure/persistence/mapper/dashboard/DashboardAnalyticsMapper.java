package com.panda.system.infrastructure.persistence.mapper.dashboard;

import com.panda.system.domain.vo.dashboard.AnalysisOverviewStatsVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 仪表盘分析页面的专用聚合查询。
 * <p>
 * 跨表标量子查询集中在同名 Mapper XML；列别名使用驼峰以匹配 VO 属性
 * （本项目未开启 MyBatis 的 mapUnderscoreToCamelCase）。
 */
@Mapper
public interface DashboardAnalyticsMapper {

    /**
     * 只返回系统域用户和公告的累计与当日指标；日志聚合由日志存储 SPI 提供，避免每次加载页面执行多次独立 COUNT 查询。
     */
    AnalysisOverviewStatsVO selectOverviewStats(
            @Param("todayStart") LocalDateTime todayStart,
            @Param("tomorrowStart") LocalDateTime tomorrowStart,
            @Param("publishedStatus") Integer publishedStatus);
}
