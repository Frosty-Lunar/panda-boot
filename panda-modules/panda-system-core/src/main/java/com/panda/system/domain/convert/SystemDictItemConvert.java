package com.panda.system.domain.convert;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.dto.dict.AddSystemDictItemDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictItemDTO;
import com.panda.system.domain.entity.SystemDictItem;
import com.panda.system.domain.vo.dict.QuerySystemDictItemVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(config = SystemMappingConfig.class)
public interface SystemDictItemConvert {

    SystemDictItemConvert INSTANCE = Mappers.getMapper(SystemDictItemConvert.class);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    SystemDictItem toEntity(AddSystemDictItemDTO source);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    SystemDictItem toEntity(UpdateSystemDictItemDTO source);

    @Mapping(target = "dictItemId", source = "id")
    @Mapping(target = "typeCode", ignore = true)
    QuerySystemDictItemVO toQueryVO(SystemDictItem source);
}
