package com.panda.system.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.entity.SystemUserUiPreference;
import com.panda.system.infrastructure.persistence.dataobject.SystemUserUiPreferenceDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * 用户界面偏好装配器：实体/DO 互转。
 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemUserUiPreferenceAssembler {

    SystemUserUiPreferenceAssembler INSTANCE = Mappers.getMapper(SystemUserUiPreferenceAssembler.class);

    SystemUserUiPreferenceDO toDO(SystemUserUiPreference source);

    SystemUserUiPreference toEntity(SystemUserUiPreferenceDO source);
}
