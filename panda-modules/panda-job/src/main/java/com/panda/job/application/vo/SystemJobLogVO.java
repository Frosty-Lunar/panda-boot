package com.panda.job.application.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 定时任务日志 VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class SystemJobLogVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long jobId;
    private String jobName;
    private String jobGroup;
    private String handlerName;
    private String jobParams;
    private Integer status;

    /** 触发类型：0=计划调度，1=手动立即执行 */
    private Integer triggerType;

    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Long durationMs;
    private String errorMessage;
    private LocalDateTime createTime;
}