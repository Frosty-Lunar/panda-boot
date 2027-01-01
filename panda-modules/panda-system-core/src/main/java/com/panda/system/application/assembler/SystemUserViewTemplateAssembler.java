package com.panda.system.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.system.domain.entity.SystemUserViewTemplate;
import com.panda.system.infrastructure.persistence.dataobject.SystemUserViewTemplateDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * 用户页面视图模板装配器：实体/DO 互转。
 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemUserViewTemplateAssembler {

    SystemUserViewTemplateAssembler INSTANCE = Mappers.getMapper(SystemUserViewTemplateAssembler.class);

    SystemUserViewTemplateDO toDO(SystemUserViewTemplate source);

    SystemUserViewTemplate toEntity(SystemUserViewTemplateDO source);
}
