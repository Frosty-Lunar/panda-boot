package com.panda.system.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.entity.SystemUserRole;
import com.panda.system.infrastructure.persistence.dataobject.SystemUserRoleDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * 用户-角色关联装配器：实体/DO 互转。
 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemUserRoleAssembler {

    SystemUserRoleAssembler INSTANCE = Mappers.getMapper(SystemUserRoleAssembler.class);

    SystemUserRoleDO toDO(SystemUserRole source);

    SystemUserRole toEntity(SystemUserRoleDO source);
}
