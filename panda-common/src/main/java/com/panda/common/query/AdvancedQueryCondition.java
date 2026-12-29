package com.panda.common.query;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 单条高级查询条件。
 *
 * @param field    字段白名单键
 * @param operator 运算符，见 `AdvancedQueryBuilder`
 * @param value    查询值
 * @param valueTo  范围查询的结束值（operator = between 时必填）
 */
@Schema(description = "高级查询条件")
public record AdvancedQueryCondition(
        @Schema(description = "字段白名单键", example = "username")
        String field,
        @Schema(description = "运算符", example = "contains")
        String operator,
        @Schema(description = "查询值", example = "admin")
        String value,
        @Schema(description = "范围查询的结束值", example = "2026-12-31 23:59:59")
        String valueTo
) {
}
