package com.panda.system.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.entity.SystemNotificationTarget;
import com.panda.system.infrastructure.persistence.dataobject.SystemNotificationTargetDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * 通知受众装配器：实体/DO 互转。
 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemNotificationTargetAssembler {

    SystemNotificationTargetAssembler INSTANCE = Mappers.getMapper(SystemNotificationTargetAssembler.class);

    SystemNotificationTargetDO toDO(SystemNotificationTarget source);

    SystemNotificationTarget toEntity(SystemNotificationTargetDO source);
}
