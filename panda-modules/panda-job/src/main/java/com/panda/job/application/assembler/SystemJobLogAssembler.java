package com.panda.job.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.job.application.vo.SystemJobLogVO;
import com.panda.job.domain.entity.SystemJobLog;
import com.panda.job.infrastructure.persistence.dataobject.SystemJobLogDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

/** 定时任务执行日志实体、数据对象与视图之间的显式映射。 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemJobLogAssembler {

    SystemJobLogAssembler INSTANCE = Mappers.getMapper(SystemJobLogAssembler.class);

    SystemJobLogVO toVO(SystemJobLog source);

    List<SystemJobLogVO> toVOList(List<SystemJobLog> source);

    SystemJobLogDO toDO(SystemJobLog source);

    SystemJobLog toEntity(SystemJobLogDO source);
}
