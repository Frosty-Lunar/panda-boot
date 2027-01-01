package com.panda.system.domain.repository;

import com.panda.common.entity.PageResult;
import com.panda.framework.repository.Repository;
import com.panda.system.domain.dto.config.QuerySystemConfigDTO;
import com.panda.system.domain.entity.SystemConfig;

import java.util.List;
import java.util.Optional;

/**
 * 系统配置仓储契约。
 */
public interface SystemConfigRepository extends Repository<SystemConfig> {

    Optional<SystemConfig> findByKey(String key);

    boolean existsByKey(String key);

    List<String> listGroups();

    PageResult<SystemConfig> page(QuerySystemConfigDTO query);

    List<SystemConfig> listForExport(QuerySystemConfigDTO query);
}
