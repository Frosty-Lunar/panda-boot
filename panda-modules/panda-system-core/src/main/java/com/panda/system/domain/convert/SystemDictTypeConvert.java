package com.panda.system.domain.convert;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.dto.dict.AddSystemDictTypeDTO;
import com.panda.system.domain.dto.dict.UpdateSystemDictTypeDTO;
import com.panda.system.domain.entity.SystemDictType;
import com.panda.system.domain.vo.dict.ExportSystemDictTypeVO;
import com.panda.system.domain.vo.dict.FindSystemDictTypeVO;
import com.panda.system.domain.vo.dict.GetAllSystemDictTypeVO;
import com.panda.system.domain.vo.dict.QuerySystemDictTypeVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper(config = SystemMappingConfig.class)
public interface SystemDictTypeConvert {

    SystemDictTypeConvert INSTANCE = Mappers.getMapper(SystemDictTypeConvert.class);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    SystemDictType toEntity(AddSystemDictTypeDTO source);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    SystemDictType toEntity(UpdateSystemDictTypeDTO source);

    @Mapping(target = "dictTypeId", source = "id")
    QuerySystemDictTypeVO toQueryVO(SystemDictType source);

    @Mapping(target = "dictTypeId", source = "id")
    FindSystemDictTypeVO toFindVO(SystemDictType source);

    @Mapping(target = "dictTypeId", source = "id")
    GetAllSystemDictTypeVO toSimpleVO(SystemDictType source);

    ExportSystemDictTypeVO toExportVO(SystemDictType source);
}
