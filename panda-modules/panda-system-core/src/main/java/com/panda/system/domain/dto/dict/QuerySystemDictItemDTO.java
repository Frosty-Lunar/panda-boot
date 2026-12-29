package com.panda.system.domain.dto.dict;

import com.panda.common.entity.PageParam;
import com.panda.common.query.AdvancedQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Schema(description = "管理后台 - 查询字典项 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class QuerySystemDictItemDTO extends PageParam {
    @Schema(description = "字典标签", example = "男")
    @Size(max = 100, message = "字典标签长度不能超过100个字符")
    private String label;

    @Schema(description = "字典类型ID", example = "1024")
    private Long dictTypeId;

    @Schema(description = "展示状态，字典类型：common_status", example = "0")
    private Integer status;

    @Schema(description = "高级查询条件，最多 4 组，每组最多 8 项")
    private AdvancedQuery advancedQuery;
}