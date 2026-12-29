package com.panda.job.application.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - Cron 表达式预览 VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CronPreviewVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "表达式是否合法")
    private Boolean valid;

    @Schema(description = "未来触发时间（最多 5 次，按时间升序）")
    private List<LocalDateTime> nextFireTimes;
}
