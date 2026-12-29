package com.panda.system.domain.convert;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.dto.role.AddSystemRoleDTO;
import com.panda.system.domain.dto.role.UpdateSystemRoleDTO;
import com.panda.system.domain.entity.SystemRole;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(config = SystemMappingConfig.class)
public interface SystemRoleConvert {

    SystemRoleConvert INSTANCE = Mappers.getMapper(SystemRoleConvert.class);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    SystemRole toEntity(AddSystemRoleDTO source);

    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "type", ignore = true)
    SystemRole toEntity(UpdateSystemRoleDTO source);
}
