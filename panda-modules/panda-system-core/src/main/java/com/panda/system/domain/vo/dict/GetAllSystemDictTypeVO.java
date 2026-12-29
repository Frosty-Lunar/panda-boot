package com.panda.system.domain.vo.dict;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;

@Schema(description = "管理后台 - 字典类型精简 Response VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class GetAllSystemDictTypeVO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "字典类型编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long dictTypeId;

    @Schema(description = "中文字典名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "性别")
    private String nameZhCn;

    @Schema(description = "英文字典名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "Gender")
    private String nameEn;

    @Schema(description = "字典类型编码", requiredMode = Schema.RequiredMode.REQUIRED, example = "sys_common_sex")
    private String typeCode;

    @Schema(description = "状态", example = "0")
    private Integer status;
}