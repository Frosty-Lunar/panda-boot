package com.panda.system.infrastructure.persistence.mapper;

import com.panda.system.domain.entity.SystemMenu;
import com.mybatisflex.core.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SystemMenuMapper extends BaseMapper<SystemMenu> {
}
