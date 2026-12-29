package com.panda.system.domain.vo.dict;

import cn.idev.excel.annotation.ExcelProperty;
import com.panda.common.entity.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;

@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理后台 - 字典类型 Response VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class QuerySystemDictTypeVO extends BaseVO {
    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "字典类型编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long dictTypeId;

    @Schema(description = "中文字典名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "性别")
    @ExcelProperty("中文字典名称")
    private String nameZhCn;

    @Schema(description = "英文字典名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "Gender")
    @ExcelProperty("英文字典名称")
    private String nameEn;

    @Schema(description = "字典类型编码", requiredMode = Schema.RequiredMode.REQUIRED, example = "sys_common_sex")
    @ExcelProperty("字典类型编码")
    private String typeCode;

    @Schema(description = "状态，字典类型：common_status", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("状态")
    private Integer status;

    @Schema(description = "备注", example = "这是一个字典类型")
    @ExcelProperty("备注")
    private String remark;
}