package com.panda.system.infrastructure.persistence.mapper;

import com.panda.system.domain.entity.SystemUsers;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SystemUsersMapper extends BaseMapper<SystemUsers> {
}
