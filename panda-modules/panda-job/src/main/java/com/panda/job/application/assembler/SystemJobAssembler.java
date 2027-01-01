package com.panda.job.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.job.application.dto.AddSystemJobDTO;
import com.panda.job.application.dto.UpdateSystemJobDTO;
import com.panda.job.application.vo.SystemJobVO;
import com.panda.job.domain.entity.SystemJob;
import com.panda.job.infrastructure.persistence.dataobject.SystemJobDO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.List;

/** 定时任务 DTO、实体、数据对象与视图之间的显式映射。 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemJobAssembler {

    SystemJobAssembler INSTANCE = Mappers.getMapper(SystemJobAssembler.class);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "lastRunTime", ignore = true)
    @Mapping(target = "nextRunTime", ignore = true)
    SystemJob toEntity(AddSystemJobDTO source);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "lastRunTime", ignore = true)
    @Mapping(target = "nextRunTime", ignore = true)
    SystemJob toEntity(UpdateSystemJobDTO source);

    @Mapping(target = "handlerGroup", ignore = true)
    @Mapping(target = "handlerClassName", ignore = true)
    @Mapping(target = "handlerDescription", ignore = true)
    SystemJobVO toVO(SystemJob source);

    List<SystemJobVO> toVOList(List<SystemJob> source);

    SystemJobDO toDO(SystemJob source);

    SystemJob toEntity(SystemJobDO source);
}
