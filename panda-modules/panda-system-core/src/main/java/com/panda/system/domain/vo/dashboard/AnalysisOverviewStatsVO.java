package com.panda.system.domain.vo.dashboard;

import lombok.Data;

/**
 * 分析页顶部指标的一次性聚合结果。
 */
@Data
public class AnalysisOverviewStatsVO {

    private Long userTotal;
    private Long userToday;
    private Long visitTotal;
    private Long visitToday;
    private Long loginTotal;
    private Long loginToday;
    private Long announcementTotal;
    private Long announcementToday;
}
