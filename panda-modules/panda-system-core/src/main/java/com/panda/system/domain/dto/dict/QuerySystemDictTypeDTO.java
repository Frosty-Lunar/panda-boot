package com.panda.system.domain.dto.dict;

import com.panda.common.entity.PageParam;
import com.panda.common.query.AdvancedQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;

@Schema(description = "管理后台 - 查询字典类型 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class QuerySystemDictTypeDTO extends PageParam {
    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "字典名称", example = "性别")
    private String name;

    @Schema(description = "字典类型编码", example = "sys_common_sex")
    private String typeCode;

    @Schema(description = "状态，字典类型：common_status", example = "0")
    private Integer status;

    @Schema(description = "高级查询条件，最多 4 组，每组最多 8 项")
    private AdvancedQuery advancedQuery;
}