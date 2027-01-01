package com.panda.system.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.entity.SystemUserNotification;
import com.panda.system.infrastructure.persistence.dataobject.SystemUserNotificationDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * 用户通知装配器：实体/DO 互转。
 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemUserNotificationAssembler {

    SystemUserNotificationAssembler INSTANCE = Mappers.getMapper(SystemUserNotificationAssembler.class);

    SystemUserNotificationDO toDO(SystemUserNotification source);

    SystemUserNotification toEntity(SystemUserNotificationDO source);
}
