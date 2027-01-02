package com.panda.system.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.dto.user.AddSystemUserDTO;
import com.panda.system.domain.dto.user.UpdateSystemUserDTO;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.vo.user.QuerySystemUserVO;
import com.panda.system.domain.vo.user.SimpleSystemUserVO;
import com.panda.system.domain.vo.user.UserImportTemplateVO;
import com.panda.system.infrastructure.persistence.dataobject.SystemUsersDO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * 系统用户装配器：DTO/实体/VO/DO 互转。
 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemUsersAssembler {

    SystemUsersAssembler INSTANCE = Mappers.getMapper(SystemUsersAssembler.class);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "contactAddress", ignore = true)
    @Mapping(target = "introduction", ignore = true)
    @Mapping(target = "loginIp", ignore = true)
    @Mapping(target = "loginTime", ignore = true)
    SystemUsers toEntity(AddSystemUserDTO source);

    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "loginIp", ignore = true)
    @Mapping(target = "loginTime", ignore = true)
    SystemUsers toEntity(UpdateSystemUserDTO source);

    @Mapping(target = "password", ignore = true)
    @Mapping(target = "remark", ignore = true)
    @Mapping(target = "avatar", ignore = true)
    @Mapping(target = "roleIds", ignore = true)
    AddSystemUserDTO toAddDTO(UserImportTemplateVO source);

    List<SimpleSystemUserVO> toSimpleVOList(List<SystemUsers> source);

    QuerySystemUserVO toQueryVO(SystemUsers source);

    SystemUsersDO toDO(SystemUsers source);

    SystemUsers toEntity(SystemUsersDO source);
}
