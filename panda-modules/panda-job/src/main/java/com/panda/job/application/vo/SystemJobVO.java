package com.panda.job.application.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 定时任务 VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class SystemJobVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String jobName;
    private String jobGroup;
    private String handlerGroup;
    private String handlerName;
    private String handlerClassName;
    private String handlerDescription;
    private String jobParams;
    private String cronExpression;
    private Integer misfirePolicy;
    private Integer concurrent;
    private Integer status;
    private LocalDateTime lastRunTime;
    private LocalDateTime nextRunTime;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}