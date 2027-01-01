package com.panda.common.query;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "高级查询排序")
public record AdvancedQuerySort(
        @Schema(description = "字段白名单键", example = "createTime")
        String field,
        @Schema(description = "排序方向：asc 或 desc", example = "desc")
        String order
) {
}
