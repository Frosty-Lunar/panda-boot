package com.panda.system.domain.dto.dict;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;

@Schema(description = "管理后台 - 更新字典项 DTO")
@Data
@AllArgsConstructor
public class UpdateSystemDictItemDTO {

    @Schema(description = "字典类型ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "字典类型ID不能为空")
    private Long dictTypeId;

    @Schema(description = "显示顺序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "显示顺序不能为空")
    private Integer sort;

    @Schema(description = "中文字典标签", requiredMode = Schema.RequiredMode.REQUIRED, example = "男")
    @NotBlank(message = "中文字典标签不能为空")
    @Size(max = 100, message = "中文字典标签长度不能超过100个字符")
    private String labelZhCn;

    @Schema(description = "英文字典标签", requiredMode = Schema.RequiredMode.REQUIRED, example = "Male")
    @NotBlank(message = "英文字典标签不能为空")
    @Size(max = 100, message = "英文字典标签长度不能超过100个字符")
    private String labelEn;

    @Schema(description = "字典值", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotBlank(message = "字典键值不能为空")
    @Size(max = 100, message = "字典键值长度不能超过100个字符")
    private String value;

    @Schema(description = "标签类型", example = "success")
    @Size(max = 50, message = "标签类型长度不能超过50个字符")
    private String tagType;

    @Schema(description = "状态，字典类型：common_status", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "状态不能为空")
    private Integer status;

    @Schema(description = "颜色类型,default、primary、success、info、warning、danger", example = "default")
    @Size(max = 50, message = "颜色类型长度不能超过50个字符")
    private String colorType;

    @Schema(description = "css 样式", example = "btn-visible")
    @Size(max = 100, message = "css 样式长度不能超过100个字符")
    private String cssClass;

    @Schema(description = "备注", example = "我是一个字典项")
    private String remark;
}