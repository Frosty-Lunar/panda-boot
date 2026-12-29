package com.panda.common.mapper;

import org.mapstruct.Builder;
import org.mapstruct.MapperConfig;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;

/** 业务对象结构映射约定：未映射目标字段必须显式处理，空列表返回可修改的空列表。 */
@MapperConfig(
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValueMappingStrategy = NullValueMappingStrategy.RETURN_NULL,
        nullValueIterableMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT,
        builder = @Builder(disableBuilder = true)
)
public interface SystemMappingConfig {
}
