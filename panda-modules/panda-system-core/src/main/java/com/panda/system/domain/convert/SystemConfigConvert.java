package com.panda.system.domain.convert;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.dto.config.AddSystemConfigDTO;
import com.panda.system.domain.dto.config.UpdateSystemConfigDTO;
import com.panda.system.domain.entity.SystemConfig;
import com.panda.system.domain.vo.config.FindSystemConfigVO;
import com.panda.system.domain.vo.config.QuerySystemConfigVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(config = SystemMappingConfig.class)
public interface SystemConfigConvert {

    SystemConfigConvert INSTANCE = Mappers.getMapper(SystemConfigConvert.class);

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
}
