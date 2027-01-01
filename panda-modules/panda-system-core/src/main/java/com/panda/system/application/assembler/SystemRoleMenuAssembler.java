package com.panda.system.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.entity.SystemRoleMenu;
import com.panda.system.infrastructure.persistence.dataobject.SystemRoleMenuDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * 角色-菜单关联装配器：实体/DO 互转。
 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemRoleMenuAssembler {

    SystemRoleMenuAssembler INSTANCE = Mappers.getMapper(SystemRoleMenuAssembler.class);

    SystemRoleMenuDO toDO(SystemRoleMenu source);

    SystemRoleMenu toEntity(SystemRoleMenuDO source);
}
