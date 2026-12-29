package com.panda.system.domain.dto.config;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;

@Schema(description = "管理后台 - 新增系统配置 DTO")
@Data
@AllArgsConstructor
public class AddSystemConfigDTO {

    @Schema(description = "配置分组，缺省归入 default", example = "product")
    @Size(max = 100, message = "配置分组长度不能超过100个字符")
    private String configGroup;

    @Schema(description = "配置键", requiredMode = Schema.RequiredMode.REQUIRED, example = "product.namespace")
    @NotBlank(message = "配置键不能为空")
    @Size(max = 128, message = "配置键长度不能超过128个字符")
    private String configKey;

    @Schema(description = "配置值", example = "PANDA")
    @Size(max = 512, message = "配置值长度不能超过512个字符")
    private String configValue;

    @Schema(description = "配置说明", example = "产品级 Redis 命名空间前缀")
    @Size(max = 255, message = "配置说明长度不能超过255个字符")
    private String description;
}
