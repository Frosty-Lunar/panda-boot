package com.panda.system.domain.convert;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.dto.menu.AddSystemMenuDTO;
import com.panda.system.domain.dto.menu.UpdateSystemMenuDTO;
import com.panda.system.domain.entity.SystemMenu;
import com.panda.system.domain.vo.menu.FindSystemMenuVO;
import com.panda.system.domain.vo.menu.GetSystemMenuTreeVO;
import com.panda.system.domain.vo.menu.QuerySystemMenuVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper(config = SystemMappingConfig.class)
public interface SystemMenuConvert {

    SystemMenuConvert INSTANCE = Mappers.getMapper(SystemMenuConvert.class);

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
}
