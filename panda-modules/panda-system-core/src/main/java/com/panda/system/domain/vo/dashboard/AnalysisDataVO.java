package com.panda.system.domain.vo.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 仪表盘分析页统计数据 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "仪表盘分析页统计数据")
public class AnalysisDataVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "顶栏卡片统计数据")
    private OverviewData overview;

    @Schema(description = "当日流量趋势折线图数据")
    private TrendsData trends;

    @Schema(description = "近十二个月访问量")
    private List<TimeSeriesItem> monthlyVisits;

    @Schema(description = "近十二个月浏览器访问分布")
    private List<PieItem> browserDistribution;

    @Schema(description = "近十二个月 API 请求方法分布")
    private List<PieItem> requestMethodDistribution;

    @Schema(description = "近十二个月成功登录终端分布")
    private List<PieItem> loginPlatformDistribution;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "仪表盘顶栏卡片数据")
    public static class OverviewData implements Serializable {
        @Schema(description = "用户量卡片")
        private CardItem user;

        @Schema(description = "访问量卡片")
        private CardItem visits;

        @Schema(description = "成功登录量卡片")
        private CardItem logins;

        @Schema(description = "已发布公告量卡片")
        private CardItem announcements;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "单个卡片指标")
    public static class CardItem implements Serializable {
        @Schema(description = "累计总量")
        private Long totalValue;

        @Schema(description = "当日新增量")
        private Long value;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "流量趋势折线图指标")
    public static class TrendsData implements Serializable {
        @Schema(description = "成功请求序列（共 24 个时段数据）")
        private List<Long> successData;

        @Schema(description = "失败请求序列（共 24 个时段数据）")
        private List<Long> failedData;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "按时间段统计的单个数据点")
    public static class TimeSeriesItem implements Serializable {
        @Schema(description = "月份，格式 yyyy-MM")
        private String period;

        @Schema(description = "数值")
        private Long value;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "通用分布图单个子项")
    public static class PieItem implements Serializable {
        @Schema(description = "名称")
        private String name;

        @Schema(description = "数值")
        private Long value;
    }
}
