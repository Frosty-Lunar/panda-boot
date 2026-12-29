package com.panda.log.application.monitor.vo.apilog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 接口日志统计返回对象。
 *
 * @author panda
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "接口日志统计返回对象")
public class ApiLogStatsVO {

    @Schema(description = "接口日志总数")
    private Long totalCount;

    @Schema(description = "成功接口日志数")
    private Long successCount;

    @Schema(description = "失败接口日志数")
    private Long failCount;

    @Schema(description = "平均响应时长（毫秒）")
    private Long avgDuration;

    @Schema(description = "今日接口日志数")
    private Long todayCount;

    @Schema(description = "今日成功率，范围 0 至 1")
    private Double todaySuccessRate;
}
