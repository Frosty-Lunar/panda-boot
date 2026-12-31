package com.panda.system.infrastructure.persistence.mapper;

import com.mybatisflex.core.BaseMapper;
import com.panda.system.infrastructure.persistence.dataobject.SystemDictTypeDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SystemDictTypeMapper extends BaseMapper<SystemDictTypeDO> {
}
