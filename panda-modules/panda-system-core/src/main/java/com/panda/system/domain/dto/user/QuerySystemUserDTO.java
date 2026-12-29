package com.panda.system.domain.dto.user;

import com.panda.common.entity.PageParam;
import com.panda.common.query.AdvancedQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.List;

import static com.panda.common.util.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理后台 - 查询用户 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class QuerySystemUserDTO extends PageParam {
    @Schema(description = "用户账号，模糊匹配")
    private String username;

    @Schema(description = "用户姓名，模糊匹配")
    private String realName;

    @Schema(description = "手机号码，模糊匹配")
    private String mobile;

    @Schema(description = "展示状态，字典类型：common_status", example = "1")
    private Integer status;

    @Schema(description = "创建时间", example = "[2022-07-01 00:00:00")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    @Size(min = 2, max = 2, message = "创建时间必须包含开始和结束时间")
    private LocalDateTime[] createTime;

    @AssertTrue(message = "创建时间必须包含开始和结束时间，且开始时间不能晚于结束时间")
    public boolean isCreateTimeRangeValid() {
        return createTime == null
                || (createTime.length == 2
                && createTime[0] != null
                && createTime[1] != null
                && !createTime[0].isAfter(createTime[1]));
    }

    @Schema(description = "角色编号", example = "1024")
    private Long roleId;

    @Schema(description = "高级查询条件，最多 4 组，每组最多 8 项")
    private AdvancedQuery advancedQuery;
}
