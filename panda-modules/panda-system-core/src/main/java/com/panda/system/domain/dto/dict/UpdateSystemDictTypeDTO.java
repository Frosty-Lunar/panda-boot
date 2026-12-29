package com.panda.system.domain.dto.dict;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;

@Schema(description = "管理后台 - 更新字典类型 DTO")
@Data
@AllArgsConstructor
public class UpdateSystemDictTypeDTO {

    @Schema(description = "中文字典名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "性别")
    @NotBlank(message = "中文字典名称不能为空")
    @Size(max = 100, message = "中文字典名称长度不能超过100个字符")
    private String nameZhCn;

    @Schema(description = "英文字典名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "Gender")
    @NotBlank(message = "英文字典名称不能为空")
    @Size(max = 100, message = "英文字典名称长度不能超过100个字符")
    private String nameEn;

    @Schema(description = "字典类型编码", requiredMode = Schema.RequiredMode.REQUIRED, example = "sys_common_sex")
    @NotBlank(message = "字典类型编码不能为空")
    @Size(max = 100, message = "字典类型编码长度不能超过100个字符")
    private String typeCode;

    @Schema(description = "状态，字典类型：common_status", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "状态不能为空")
    private Integer status;

    @Schema(description = "备注", example = "这是一个字典类型")
    private String remark;
}