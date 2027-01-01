package com.panda.file.domain.repository;

import com.panda.common.entity.PageResult;
import com.panda.framework.repository.Repository;
import com.panda.file.domain.dto.oss.QuerySystemOssConfigDTO;
import com.panda.file.domain.entity.SystemOssConfig;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统存储配置仓储契约。
 */
public interface SystemOssConfigRepository extends Repository<SystemOssConfig> {

    PageResult<SystemOssConfig> page(QuerySystemOssConfigDTO query);

    boolean existsByName(String name, Long excludeId);

    SystemOssConfig findActive();

    SystemOssConfig findActiveForUpdate();

    SystemOssConfig findByIdForUpdate(Long id);

    int updateActive(Long id, boolean active);

    int updateConfiguration(SystemOssConfig config);

    int markHealthSuccess(Long id, LocalDateTime checkTime, Integer healthAvailable);

    int markHealthFailure(Long id, LocalDateTime checkTime, Integer healthUnavailable, String errorMessage);

    List<SystemOssConfig> listEnabledConfigs();

    List<SystemOssConfig> listAllConfigs();
}
