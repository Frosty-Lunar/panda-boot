package com.panda.system.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.dto.config.AddSystemConfigDTO;
import com.panda.system.domain.dto.config.UpdateSystemConfigDTO;
import com.panda.system.domain.entity.SystemConfig;
import com.panda.system.domain.vo.config.FindSystemConfigVO;
import com.panda.system.domain.vo.config.QuerySystemConfigVO;
import com.panda.system.infrastructure.persistence.dataobject.SystemConfigDO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

/**
 * 系统配置装配器：DTO/实体/VO/DO 互转。
 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemConfigAssembler {

    SystemConfigAssembler INSTANCE = Mappers.getMapper(SystemConfigAssembler.class);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    SystemConfig toEntity(AddSystemConfigDTO source);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "configKey", ignore = true)
    SystemConfig toEntity(UpdateSystemConfigDTO source);

    @Mapping(target = "configId", ignore = true)
    QuerySystemConfigVO toQueryVO(SystemConfig source);

    @Mapping(target = "configId", ignore = true)
    FindSystemConfigVO toFindVO(SystemConfig source);

    SystemConfigDO toDO(SystemConfig source);

    SystemConfig toEntity(SystemConfigDO source);
}
