package com.panda.system.domain.vo.dict;

import cn.idev.excel.annotation.ExcelProperty;
import com.panda.common.annotations.DictFormat;
import com.panda.system.domain.convert.DictConvert;
import com.panda.common.constant.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 字典类型 Response VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ExportSystemDictTypeVO implements Serializable {
    @Serial
    private static final long serialVersionUID = -3551100554599929477L;

    @Schema(description = "字典类型编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("字典主键")
    private Long id;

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
    @ExcelProperty(value = "字典状态", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.COMMON_STATUS)
    private Integer status;

    @Schema(description = "备注", example = "快乐的备注")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED, example = "时间戳格式")
    @ExcelProperty("创建时间")
    private LocalDateTime createTime;
}