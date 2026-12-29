package com.panda.common.query;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 列表页高级查询条件。
 *
 * 前端「高级查询」视图提交的结构，由 `AdvancedQueryBuilder` 转换成
 * 受控的 SQL 条件。字段白名单由各业务模块自行声明，避免任意字段被拼进查询。
 *
 * @param groups 条件组，组间为 AND
 */
@Schema(description = "高级查询条件，最多 4 组，每组最多 8 项")
public record AdvancedQuery(
        List<AdvancedQueryGroup> groups
) {
}
