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
@Schema(description = "系统定时任务")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(value = "system_job")
public class SystemJob extends BaseEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "任务名称")
    private String jobName;

    @Schema(description = "任务分组")
    private String jobGroup;

    @Schema(description = "处理器名称")
    private String handlerName;

    @Schema(description = "任务参数 JSON")
    private String jobParams;

    @Schema(description = "Cron 表达式")
    private String cronExpression;

    @Schema(description = "错过执行策略：1=立即执行，2=执行一次，3=放弃执行")
    private Integer misfirePolicy;

    @Schema(description = "是否允许并发：0=禁止，1=允许")
    private Integer concurrent;

    @Schema(description = "任务状态：0=启用，1=停用")
    private Integer status;

    @Schema(description = "最近执行时间")
    private LocalDateTime lastRunTime;

    @Schema(description = "下次执行时间")
    private LocalDateTime nextRunTime;

    @Schema(description = "备注")
    private String remark;
}