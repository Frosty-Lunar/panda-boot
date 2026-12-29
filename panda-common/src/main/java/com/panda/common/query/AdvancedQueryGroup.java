package com.panda.common.query;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 一组高级查询条件。
 *
 * @param match      组内组合方式：all = AND，any = OR
 * @param conditions 组内条件
 */
@Schema(description = "高级查询条件组")
public record AdvancedQueryGroup(
        @Schema(description = "组内组合方式", example = "all")
        String match,
        @Schema(description = "组内条件")
        List<AdvancedQueryCondition> conditions
) {
}
