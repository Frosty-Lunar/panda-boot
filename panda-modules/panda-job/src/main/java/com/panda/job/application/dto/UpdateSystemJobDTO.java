package com.panda.job.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;

@Schema(description = "管理后台 - 修改定时任务 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class UpdateSystemJobDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "任务名称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "任务名称不能为空")
    private String jobName;

    @Schema(description = "任务分组", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "任务分组不能为空")
    private String jobGroup;

    @Schema(description = "处理器名称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "处理器名称不能为空")
    private String handlerName;

    @Schema(description = "任务参数 JSON Map")
    private String jobParams;

    @Schema(description = "Cron 表达式", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "Cron 表达式不能为空")
    private String cronExpression;

    @Schema(description = "错过执行策略：1=立即执行，2=执行一次，3=放弃执行")
    private Integer misfirePolicy;

    @Schema(description = "是否允许并发：0=禁止，1=允许")
    private Integer concurrent;

    @Schema(description = "任务状态：0=启用，1=停用")
    @NotNull(message = "任务状态不能为空")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}