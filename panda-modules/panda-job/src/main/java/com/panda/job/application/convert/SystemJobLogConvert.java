package com.panda.job.application.convert;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.job.domain.entity.SystemJobLog;
import com.panda.job.application.vo.SystemJobLogVO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper(config = SystemMappingConfig.class)
public interface SystemJobLogConvert {

    SystemJobLogConvert INSTANCE = Mappers.getMapper(SystemJobLogConvert.class);

    SystemJobLogVO toVO(SystemJobLog source);

    List<SystemJobLogVO> toVOList(List<SystemJobLog> source);
}
