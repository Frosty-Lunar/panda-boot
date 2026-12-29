package com.panda.job.domain.entity;

import com.panda.framework.entity.BaseEntity;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@EqualsAndHashCode(callSuper = true)
@Schema(description = "系统定时任务执行日志")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_job_log")
public class SystemJobLog extends BaseEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "任务ID")
    private Long jobId;

    @Schema(description = "任务名称")
    private String jobName;

    @Schema(description = "任务分组")
    private String jobGroup;

    @Schema(description = "处理器名称")
    private String handlerName;

    @Schema(description = "本次执行任务参数 JSON Map")
    private String jobParams;

    @Schema(description = "执行状态：0=成功，1=失败")
    private Integer status;

    @Schema(description = "触发类型：0=计划调度，1=手动立即执行")
    private Integer triggerType;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "执行耗时，单位毫秒")
    private Long durationMs;

    @Schema(description = "异常信息")
    private String errorMessage;
}