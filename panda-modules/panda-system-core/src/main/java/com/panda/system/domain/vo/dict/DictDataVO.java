package com.panda.system.domain.vo.dict;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Schema(description = "管理后台 - 字典渲染数据 Response VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class DictDataVO {

    @Schema(description = "字典项编号")
    private Long dictItemId;
    @Schema(description = "字典类型编号")
    private Long dictTypeId;
    @Schema(description = "字典类型编码")
    private String typeCode;
    @Schema(description = "中文字典标签")
    private String labelZhCn;
    @Schema(description = "英文字典标签")
    private String labelEn;
    @Schema(description = "字典值")
    private String value;
    @Schema(description = "标签类型")
    private String tagType;
    @Schema(description = "颜色类型")
    private String colorType;
    @Schema(description = "css 样式")
    private String cssClass;
    @Schema(description = "字典状态")
    private Integer status;
    @Schema(description = "排序")
    private Integer sort;
}