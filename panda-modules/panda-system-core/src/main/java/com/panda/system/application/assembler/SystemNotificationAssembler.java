package com.panda.system.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.dto.notification.AddSystemNotificationDTO;
import com.panda.system.domain.dto.notification.UpdateSystemNotificationDTO;
import com.panda.system.domain.entity.SystemNotification;
import com.panda.system.domain.vo.notification.FindSystemNotificationVO;
import com.panda.system.domain.vo.notification.QuerySystemNotificationVO;
import com.panda.system.infrastructure.persistence.dataobject.SystemNotificationDO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

/**
 * 系统通知装配器：DTO/实体/VO/DO 互转。
 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemNotificationAssembler {

    SystemNotificationAssembler INSTANCE = Mappers.getMapper(SystemNotificationAssembler.class);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "targetType", ignore = true)
    @Mapping(target = "targetIds", ignore = true)
    @Mapping(target = "targetRules", ignore = true)
    @Mapping(target = "targetIncludeAll", ignore = true)
    @Mapping(target = "targetExcludeAll", ignore = true)
    @Mapping(target = "deliverChannels", ignore = true)
    @Mapping(target = "remindChannels", ignore = true)
    @Mapping(target = "attachments", ignore = true)
    @Mapping(target = "publishTime", ignore = true)
    @Mapping(target = "publishEndTime", ignore = true)
    @Mapping(target = "status", ignore = true)
    SystemNotification toEntity(AddSystemNotificationDTO source);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "targetType", ignore = true)
    @Mapping(target = "targetIds", ignore = true)
    @Mapping(target = "targetRules", ignore = true)
    @Mapping(target = "targetIncludeAll", ignore = true)
    @Mapping(target = "targetExcludeAll", ignore = true)
    @Mapping(target = "deliverChannels", ignore = true)
    @Mapping(target = "remindChannels", ignore = true)
    @Mapping(target = "attachments", ignore = true)
    @Mapping(target = "publishTime", ignore = true)
    @Mapping(target = "publishEndTime", ignore = true)
    @Mapping(target = "status", ignore = true)
    SystemNotification toEntity(UpdateSystemNotificationDTO source);

    @Mapping(target = "targetIds", ignore = true)
    @Mapping(target = "targetRules", ignore = true)
    @Mapping(target = "deliverChannels", ignore = true)
    @Mapping(target = "attachments", ignore = true)
    QuerySystemNotificationVO toQueryVO(SystemNotification source);

    @Mapping(target = "targetIds", ignore = true)
    @Mapping(target = "targetRules", ignore = true)
    @Mapping(target = "deliverChannels", ignore = true)
    @Mapping(target = "attachments", ignore = true)
    FindSystemNotificationVO toFindVO(SystemNotification source);

    SystemNotificationDO toDO(SystemNotification source);

    SystemNotification toEntity(SystemNotificationDO source);
}
