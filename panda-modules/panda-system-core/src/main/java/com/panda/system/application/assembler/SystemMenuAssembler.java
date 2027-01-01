package com.panda.system.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.dto.menu.AddSystemMenuDTO;
import com.panda.system.domain.dto.menu.UpdateSystemMenuDTO;
import com.panda.system.domain.entity.SystemMenu;
import com.panda.system.domain.vo.menu.FindSystemMenuVO;
import com.panda.system.domain.vo.menu.GetSystemMenuTreeVO;
import com.panda.system.domain.vo.menu.QuerySystemMenuVO;
import com.panda.system.infrastructure.persistence.dataobject.SystemMenuDO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * 系统菜单装配器：DTO/实体/VO/DO 互转。
 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemMenuAssembler {

    SystemMenuAssembler INSTANCE = Mappers.getMapper(SystemMenuAssembler.class);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    SystemMenu toEntity(AddSystemMenuDTO source);

    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    SystemMenu toEntity(UpdateSystemMenuDTO source);

    List<QuerySystemMenuVO> toQueryVOList(List<SystemMenu> source);

    FindSystemMenuVO toFindVO(SystemMenu source);

    @Mapping(target = "children", ignore = true)
    GetSystemMenuTreeVO toTreeVO(SystemMenu source);

    SystemMenuDO toDO(SystemMenu source);

    SystemMenu toEntity(SystemMenuDO source);
}
