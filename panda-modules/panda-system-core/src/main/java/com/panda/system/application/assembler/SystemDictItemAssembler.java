package com.panda.system.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.dto.dict.AddSystemDictItemDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictItemDTO;
import com.panda.system.domain.entity.SystemDictItem;
import com.panda.system.domain.vo.dict.QuerySystemDictItemVO;
import com.panda.system.infrastructure.persistence.dataobject.SystemDictItemDO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

/**
 * 字典项装配器：DTO/实体/VO/DO 互转。
 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemDictItemAssembler {

    SystemDictItemAssembler INSTANCE = Mappers.getMapper(SystemDictItemAssembler.class);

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

    SystemDictItemDO toDO(SystemDictItem source);

    SystemDictItem toEntity(SystemDictItemDO source);
}
