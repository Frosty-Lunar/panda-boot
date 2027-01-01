package com.panda.common.query;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 列表页高级查询条件。
 *
 * 前端「高级查询」视图提交的结构，由 `AdvancedQueryBuilder` 转换成
 * 受控的 SQL 条件。字段白名单由各业务模块自行声明，避免任意字段被拼进查询。
 *
 * @param groups 条件组
 * @param match 根组组合方式：all = AND（默认），any = OR
 * @param sorting 按优先级排列的排序字段
 */
@Schema(description = "高级查询条件")
public record AdvancedQuery(
        List<AdvancedQueryGroup> groups,
        String match,
        List<AdvancedQuerySort> sorting
) {
    public AdvancedQuery(List<AdvancedQueryGroup> groups) {
        this(groups, null, null);
    }

    public AdvancedQuery(List<AdvancedQueryGroup> groups, String match) {
        this(groups, match, null);
    }
}
