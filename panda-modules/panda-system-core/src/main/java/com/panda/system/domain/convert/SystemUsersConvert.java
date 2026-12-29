package com.panda.system.domain.convert;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.dto.user.AddSystemUserDTO;
import com.panda.system.domain.dto.user.UpdateSystemUserDTO;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.vo.user.SimpleSystemUserVO;
import com.panda.system.domain.vo.user.UserImportTemplateVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper(config = SystemMappingConfig.class)
public interface SystemUsersConvert {

    SystemUsersConvert INSTANCE = Mappers.getMapper(SystemUsersConvert.class);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "contactAddress", ignore = true)
    @Mapping(target = "introduction", ignore = true)
    @Mapping(target = "authVersion", ignore = true)
    @Mapping(target = "loginIp", ignore = true)
    @Mapping(target = "loginTime", ignore = true)
    SystemUsers toEntity(AddSystemUserDTO source);

    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "authVersion", ignore = true)
    @Mapping(target = "loginIp", ignore = true)
    @Mapping(target = "loginTime", ignore = true)
    SystemUsers toEntity(UpdateSystemUserDTO source);

    @Mapping(target = "password", ignore = true)
    @Mapping(target = "remark", ignore = true)
    @Mapping(target = "avatar", ignore = true)
    AddSystemUserDTO toAddDTO(UserImportTemplateVO source);

    List<SimpleSystemUserVO> toSimpleVOList(List<SystemUsers> source);
}
