package com.panda.job.application.dto;

import com.panda.common.entity.PageParam;
import com.panda.common.query.AdvancedQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import jakarta.validation.constraints.AssertTrue;

import java.io.Serial;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 查询定时任务日志 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class QuerySystemJobLogDTO extends PageParam {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "任务ID")
    private Long jobId;

    @Schema(description = "任务名称")
    private String jobName;

    @Schema(description = "处理器名称")
    private String handlerName;

    @Schema(description = "执行状态：0=成功，1=失败")
    private Integer status;

    @Schema(description = "触发类型：0=计划调度，1=手动立即执行")
    private Integer triggerType;

    @Schema(description = "开始时间起点")
    private LocalDateTime startTimeBegin;

    @Schema(description = "开始时间终点")
    private LocalDateTime startTimeEnd;

    @Schema(description = "高级查询条件")
    private AdvancedQuery advancedQuery;

    @AssertTrue(message = "开始时间范围不合法")
    public boolean isStartTimeRangeValid() {
        return startTimeBegin == null || startTimeEnd == null || !startTimeBegin.isAfter(startTimeEnd);
    }
}
