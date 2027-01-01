package com.panda.file.application.assembler;

import com.panda.common.mapper.SystemMappingConfig;
import com.panda.file.domain.dto.oss.AddSystemOssConfigDTO;
import com.panda.file.domain.dto.oss.UpdateSystemOssConfigDTO;
import com.panda.file.domain.entity.SystemOssConfig;
import com.panda.file.domain.vo.oss.FindSystemOssConfigVO;
import com.panda.file.domain.vo.oss.QuerySystemOssConfigVO;
import com.panda.file.infrastructure.persistence.dataobject.SystemOssConfigDO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.List;

/** 存储配置 DTO、实体、数据对象与视图之间的显式映射。 */
@Mapper(config = SystemMappingConfig.class)
public interface SystemOssConfigAssembler {

    SystemOssConfigAssembler INSTANCE = Mappers.getMapper(SystemOssConfigAssembler.class);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "healthStatus", ignore = true)
    @Mapping(target = "lastCheckTime", ignore = true)
    @Mapping(target = "lastSuccessTime", ignore = true)
    @Mapping(target = "lastFailureTime", ignore = true)
    @Mapping(target = "failureCount", ignore = true)
    @Mapping(target = "lastErrorMessage", ignore = true)
    SystemOssConfig toEntity(AddSystemOssConfigDTO source);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "healthStatus", ignore = true)
    @Mapping(target = "lastCheckTime", ignore = true)
    @Mapping(target = "lastSuccessTime", ignore = true)
    @Mapping(target = "lastFailureTime", ignore = true)
    @Mapping(target = "failureCount", ignore = true)
    @Mapping(target = "lastErrorMessage", ignore = true)
    SystemOssConfig toEntity(UpdateSystemOssConfigDTO source);

    @Mapping(target = "secretConfigured", ignore = true)
    @Mapping(target = "localRootConfigured", ignore = true)
    QuerySystemOssConfigVO toQueryVO(SystemOssConfig source);

    @Mapping(target = "secretConfigured", ignore = true)
    @Mapping(target = "localRootConfigured", ignore = true)
    FindSystemOssConfigVO toFindVO(SystemOssConfig source);

    List<QuerySystemOssConfigVO> toQueryVOList(List<SystemOssConfig> source);

    SystemOssConfigDO toDO(SystemOssConfig source);

    SystemOssConfig toEntity(SystemOssConfigDO source);
}
