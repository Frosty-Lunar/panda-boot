package com.panda.system.domain.vo.dict;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Schema(description = "管理后台 - 数据字典 VO")
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class QueryAllSystemDictVO {
    @Schema(description = "字典项编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long dictItemId;

    @Schema(description = "字典类型编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long dictTypeId;

    @Schema(description = "字典类型编码", requiredMode = Schema.RequiredMode.REQUIRED, example = "system_user_sex")
    private String typeCode;

    @Schema(description = "字典键值", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private String value;

    @Schema(description = "中文字典标签", requiredMode = Schema.RequiredMode.REQUIRED, example = "男")
    private String labelZhCn;

    @Schema(description = "英文字典标签", requiredMode = Schema.RequiredMode.REQUIRED, example = "Male")
    private String labelEn;

    @Schema(description = "标签类型", example = "success")
    private String tagType;

    @Schema(description = "颜色类型，default、primary、success、info、warning、danger", example = "default")
    private String colorType;

    @Schema(description = "css 样式", example = "btn-visible")
    private String cssClass;

    @Schema(description = "状态", example = "0")
    private Integer status;

    @Schema(description = "排序", example = "1")
    private Integer sort;
}