package com.panda.log.store.mysql.mapper;

import com.mybatisflex.core.BaseMapper;
import com.panda.log.store.mysql.dataobject.AuditLogDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AuditLogMapper extends BaseMapper<AuditLogDO> {
}
