package com.panda.log.application.monitor.dto.loginlog;

import com.panda.common.entity.PageParam;
import com.panda.common.query.AdvancedQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import static com.panda.common.util.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

/**
 * 登录日志查询DTO
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Schema(description = "登录日志查询参数")
public class LoginLogQueryDTO extends PageParam {

    /**
     * 用户名
     */
    @Schema(description = "用户名")
    @Size(max = 50, message = "用户名长度不能超过50个字符")
    private String username;

    /**
     * 真实姓名
     */
    @Schema(description = "真实姓名")
    @Size(max = 50, message = "真实姓名长度不能超过50个字符")
    private String realName;

    /**
     * 登录IP地址
     */
    @Schema(description = "登录IP地址")
    @Size(max = 64, message = "登录IP长度不能超过64个字符")
    private String loginIp;

    /**
     * 登录状态：1-成功，0-失败
     */
    @Schema(description = "登录状态：1-成功，0-失败")
    @Min(value = 0, message = "登录状态最小值为0")
    @Max(value = 1, message = "登录状态最大值为1")
    private Integer loginStatus;

    /**
     * 登录类型：1-用户名密码登录，2-手机号登录，3-邮箱登录，4-第三方登录
     */
    @Schema(description = "登录类型：1-用户名密码登录，2-手机号登录，3-邮箱登录，4-第三方登录")
    @Min(value = 1, message = "登录类型最小值为1")
    @Max(value = 5, message = "登录类型最大值为5")
    private Integer loginType;

    /**
     * 登录开始时间
     */
    @Schema(description = "登录开始时间", example = "2024-01-01 00:00:00")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime loginStartTime;

    /**
     * 登录结束时间
     */
    @Schema(description = "登录结束时间", example = "2024-01-01 23:59:59")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime loginEndTime;
@AssertTrue(message = "登录时间范围不合法")
    public boolean isLoginTimeRangeValid() {
        return loginStartTime == null || loginEndTime == null || !loginStartTime.isAfter(loginEndTime);
    }

    @Schema(description = "高级查询条件，最多 4 组，每组最多 8 项")
    private AdvancedQuery advancedQuery;
}
