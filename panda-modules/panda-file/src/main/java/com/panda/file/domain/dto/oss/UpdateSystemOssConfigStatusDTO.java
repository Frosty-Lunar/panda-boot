package com.panda.file.domain.dto.oss;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;
import java.io.Serializable;

@Schema(description = "管理后台 - 更新 OSS 配置状态 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class UpdateSystemOssConfigStatusDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "状态不能为空")
    @Schema(description = "状态：0=启用，1=停用", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    private Integer status;
}
