package com.panda.job.infrastructure.persistence.mapper;

import com.mybatisflex.core.BaseMapper;
import com.panda.job.infrastructure.persistence.dataobject.SystemJobDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SystemJobMapper extends BaseMapper<SystemJobDO> {
}
