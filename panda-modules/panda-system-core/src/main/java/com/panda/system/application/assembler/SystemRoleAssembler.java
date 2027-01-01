package com.panda.system.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.dto.role.AddSystemRoleDTO;
import com.panda.system.domain.dto.role.UpdateSystemRoleDTO;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.vo.role.ExportSystemRoleVO;
import com.panda.system.domain.vo.role.FindSystemRoleVO;
import com.panda.system.domain.vo.role.GetAllSystemRoleVO;
import com.panda.system.domain.vo.role.QuerySystemRoleVO;
import com.panda.system.domain.vo.role.SystemRoleVO;
import com.panda.system.infrastructure.persistence.dataobject.SystemRoleDO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

/**
 * 系统角色装配器：DTO/实体/VO/DO 互转。
 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemRoleAssembler {

    SystemRoleAssembler INSTANCE = Mappers.getMapper(SystemRoleAssembler.class);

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

    QuerySystemRoleVO toQueryVO(SystemRole source);

    FindSystemRoleVO toFindVO(SystemRole source);

    ExportSystemRoleVO toExportVO(SystemRole source);

    GetAllSystemRoleVO toGetAllVO(SystemRole source);

    SystemRoleVO toRoleVO(SystemRole source);

    SystemRoleDO toDO(SystemRole source);

    SystemRole toEntity(SystemRoleDO source);
}
