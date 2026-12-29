package com.panda.system.infrastructure.persistence.mapper;

import com.panda.system.domain.entity.SystemConfig;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SystemConfigMapper extends BaseMapper<SystemConfig> {
}
