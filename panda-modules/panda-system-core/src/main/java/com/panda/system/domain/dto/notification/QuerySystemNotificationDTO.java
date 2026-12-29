package com.panda.system.domain.dto.notification;

import com.panda.common.entity.PageParam;
import com.panda.common.query.AdvancedQuery;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serial;
import java.time.LocalDateTime;

import static com.panda.common.util.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

/**
 * 管理后台 - 查询通知 DTO
 *
 * @author panda
 */
@Schema(description = "管理后台 - 查询通知 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class QuerySystemNotificationDTO extends PageParam {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "通知标题（模糊匹配）", example = "系统升级")
    private String title;

    @Schema(description = "公告栏目（notification_category 字典值）", example = "system")
    private String category;

    @Schema(description = "优先级：NORMAL/IMPORTANT/URGENT", example = "NORMAL")
    private String priority;

    @Schema(description = "目标类型：ALL/ROLE/USER/RULES（按规则段实际受众匹配）", example = "ALL")
    private String targetType;

    @Schema(description = "状态：0=草稿，1=已发布，2=已撤回，3=未发布（定时等待），4=已过期", example = "1")
    @Min(value = 0, message = "通知状态最小值为0")
    @Max(value = 4, message = "通知状态最大值为4")
    private Integer status;

    @Schema(description = "创建开始时间", example = "2026-07-01 00:00:00")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime startCreateTime;

    @Schema(description = "创建结束时间", example = "2026-07-07 23:59:59")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime endCreateTime;

    @AssertTrue(message = "创建时间范围不合法")
    public boolean isCreateTimeRangeValid() {
        return startCreateTime == null || endCreateTime == null || !startCreateTime.isAfter(endCreateTime);
    }

    @Schema(description = "高级查询条件，最多 4 组，每组最多 8 项")
    private AdvancedQuery advancedQuery;
}
