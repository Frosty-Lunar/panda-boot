package com.panda.system.domain.vo.dict;

import cn.idev.excel.annotation.ExcelProperty;
import com.panda.common.entity.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理后台 - 字典项 Response VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class QuerySystemDictItemVO extends BaseVO {

    @Schema(description = "字典项编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long dictItemId;

    @Schema(description = "字典类型编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long dictTypeId;

    @Schema(description = "字典类型编码", requiredMode = Schema.RequiredMode.REQUIRED, example = "sys_common_sex")
    @ExcelProperty("字典类型编码")
    private String typeCode;

    @Schema(description = "显示顺序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("字典排序")
    private Integer sort;

    @Schema(description = "中文字典标签", requiredMode = Schema.RequiredMode.REQUIRED, example = "男")
    @ExcelProperty("中文字典标签")
    private String labelZhCn;

    @Schema(description = "英文字典标签", requiredMode = Schema.RequiredMode.REQUIRED, example = "Male")
    @ExcelProperty("英文字典标签")
    private String labelEn;

    @Schema(description = "字典值", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("字典键值")
    private String value;

    @Schema(description = "标签类型", example = "success")
    private String tagType;

    @Schema(description = "状态，字典类型：common_status", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer status;

    @Schema(description = "颜色类型,default、primary、success、info、warning、danger", example = "default")
    private String colorType;

    @Schema(description = "css 样式", example = "btn-visible")
    private String cssClass;

    @Schema(description = "备注", example = "我是一个角色")
    private String remark;
}