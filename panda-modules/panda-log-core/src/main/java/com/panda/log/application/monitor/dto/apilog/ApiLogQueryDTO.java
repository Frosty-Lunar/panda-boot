package com.panda.log.application.monitor.dto.apilog;

import com.panda.common.entity.PageParam;
import com.panda.common.query.AdvancedQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/**
 * 接口日志查询 DTO
 *
 * @author panda
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Schema(description = "接口日志查询DTO")
public class ApiLogQueryDTO extends PageParam {

    /**
     * 链路追踪ID
     */
    @Schema(description = "链路追踪ID")
    @Size(max = 64, message = "链路追踪ID长度不能超过64个字符")
    private String traceId;

    /**
     * 用户ID
     */
    @Schema(description = "用户ID")
    @Positive(message = "用户ID必须为正整数")
    private Long userId;

    /**
     * 用户名
     */
    @Schema(description = "用户名")
    @Size(max = 30, message = "用户名长度不能超过30个字符")
    private String username;

    /**
     * 接口名称
     */
    @Schema(description = "接口名称")
    @Size(max = 100, message = "接口名称长度不能超过100个字符")
    private String apiName;

    /**
     * 请求方式
     */
    @Schema(description = "请求方式")
    @Size(max = 10, message = "请求方式长度不能超过10个字符")
    private String requestMethod;

    /**
     * 请求URL
     */
    @Schema(description = "请求URL")
    @Size(max = 500, message = "请求URL长度不能超过500个字符")
    private String requestUrl;

    /**
     * 客户端IP
     */
    @Schema(description = "客户端IP")
    @Size(max = 50, message = "客户端IP长度不能超过50个字符")
    private String clientIp;

    /**
     * 是否成功
     */
    @Schema(description = "是否成功")
    private Boolean success;

    /**
     * 开始时间-开始
     */
    @Schema(description = "开始时间-开始")
    private LocalDateTime startTimeBegin;

    /**
     * 开始时间-结束
     */
    @Schema(description = "开始时间-结束")
    private LocalDateTime startTimeEnd;

    /**
     * 执行时长最小值(毫秒)
     */
    @Schema(description = "执行时长最小值(毫秒)")
    @PositiveOrZero(message = "执行时长最小值不能为负数")
    private Long durationMin;

    /**
     * 执行时长最大值(毫秒)
     */
    @Schema(description = "执行时长最大值(毫秒)")
    @PositiveOrZero(message = "执行时长最大值不能为负数")
    private Long durationMax;
@AssertTrue(message = "开始时间范围不合法")
    public boolean isStartTimeRangeValid() {
        return startTimeBegin == null || startTimeEnd == null || !startTimeBegin.isAfter(startTimeEnd);
    }

    @AssertTrue(message = "执行时长范围不合法")
    public boolean isDurationRangeValid() {
        return durationMin == null || durationMax == null || durationMin <= durationMax;
    }

    @Schema(description = "高级查询条件，最多 4 组，每组最多 8 项")
    private AdvancedQuery advancedQuery;
}
