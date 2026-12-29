package com.panda.system.domain.dto.config;

import com.panda.common.entity.PageParam;
import com.panda.common.query.AdvancedQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;

@Schema(description = "管理后台 - 查询系统配置 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class QuerySystemConfigDTO extends PageParam {
    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "配置分组", example = "product")
    private String configGroup;

    @Schema(description = "配置键", example = "product.namespace")
    private String configKey;

    @Schema(description = "配置说明", example = "产品命名空间")
    private String description;

    @Schema(description = "高级查询条件，最多 4 组，每组最多 8 项")
    private AdvancedQuery advancedQuery;
}
