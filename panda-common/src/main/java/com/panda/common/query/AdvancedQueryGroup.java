package com.panda.common.query;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 一组高级查询条件。
 *
 * @param match      组内组合方式：all = AND，any = OR
 * @param conditions 组内条件
 * @param groups     嵌套条件组，与本组条件一起按 match 组合
 */
@Schema(description = "高级查询条件组")
public record AdvancedQueryGroup(
        @Schema(description = "组内组合方式", example = "all")
        String match,
        @Schema(description = "组内条件")
        List<AdvancedQueryCondition> conditions,
        @Schema(description = "嵌套条件组")
        List<AdvancedQueryGroup> groups
) {
    public AdvancedQueryGroup(String match, List<AdvancedQueryCondition> conditions) {
        this(match, conditions, null);
    }
}
