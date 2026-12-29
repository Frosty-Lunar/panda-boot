package com.panda.file.domain.dto.oss;

import com.panda.common.entity.PageParam;
import com.panda.common.query.AdvancedQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.io.Serial;

@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理后台 - 查询 OSS 配置 DTO")
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class QuerySystemOssConfigDTO extends PageParam {
    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "配置名称，模糊匹配")
    private String name;

    @Schema(description = "Endpoint，模糊匹配")
    private String endpoint;

    @Schema(description = "Bucket 名称，模糊匹配")
    private String bucketName;

    @Schema(description = "状态：0=启用，1=停用")
    private Integer status;

    @Schema(description = "健康状态：0=未知，1=可用，2=不可用")
    private Integer healthStatus;

    @Schema(description = "高级查询条件，最多 4 组，每组最多 8 项")
    private AdvancedQuery advancedQuery;
}
