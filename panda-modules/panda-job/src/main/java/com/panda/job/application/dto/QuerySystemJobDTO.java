package com.panda.job.application.dto;

import com.panda.common.entity.PageParam;
import com.panda.common.query.AdvancedQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;

@Schema(description = "管理后台 - 查询定时任务 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class QuerySystemJobDTO extends PageParam {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "任务名称")
    private String jobName;

    @Schema(description = "任务分组")
    private String jobGroup;

    @Schema(description = "处理器名称")
    private String handlerName;

    @Schema(description = "任务状态：0=启用，1=停用")
    private Integer status;

    @Schema(description = "高级查询条件，最多 4 组，每组最多 8 项")
    private AdvancedQuery advancedQuery;
}