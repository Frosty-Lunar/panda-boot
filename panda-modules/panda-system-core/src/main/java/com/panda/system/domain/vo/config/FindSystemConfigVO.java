package com.panda.system.domain.vo.config;

import com.panda.common.entity.BaseVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;

@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理后台 - 系统配置详情 VO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class FindSystemConfigVO extends BaseVO {
    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "配置编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long configId;

    @Schema(description = "配置分组", requiredMode = Schema.RequiredMode.REQUIRED, example = "product")
    private String configGroup;

    @Schema(description = "配置键", requiredMode = Schema.RequiredMode.REQUIRED, example = "product.namespace")
    private String configKey;

    @Schema(description = "配置值", example = "PANDA")
    private String configValue;

    @Schema(description = "配置说明", example = "产品级 Redis 命名空间前缀")
    private String description;
}
