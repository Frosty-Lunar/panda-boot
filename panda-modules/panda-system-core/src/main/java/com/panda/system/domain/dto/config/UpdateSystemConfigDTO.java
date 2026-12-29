package com.panda.system.domain.dto.config;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;

@Schema(description = "管理后台 - 更新系统配置 DTO（配置键创建后不可修改）")
@Data
@AllArgsConstructor
public class UpdateSystemConfigDTO {

    @Schema(description = "配置分组", example = "product")
    @Size(max = 100, message = "配置分组长度不能超过100个字符")
    private String configGroup;

    @Schema(description = "配置值", example = "PANDA")
    @Size(max = 512, message = "配置值长度不能超过512个字符")
    private String configValue;

    @Schema(description = "配置说明", example = "产品级 Redis 命名空间前缀")
    @Size(max = 255, message = "配置说明长度不能超过255个字符")
    private String description;
}
