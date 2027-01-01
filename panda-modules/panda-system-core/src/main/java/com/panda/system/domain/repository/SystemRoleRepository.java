package com.panda.system.domain.repository;

import com.panda.common.entity.PageResult;
import com.panda.framework.repository.Repository;
import com.panda.system.domain.dto.role.QuerySystemRoleDTO;
import com.panda.system.domain.entity.SystemRole;

import java.util.List;

/**
 * 系统角色仓储契约。
 */
public interface SystemRoleRepository extends Repository<SystemRole> {

    boolean existsByName(String name, Long excludeId);

    boolean existsByCode(String code, Long excludeId);

    PageResult<SystemRole> page(QuerySystemRoleDTO query);

    List<SystemRole> listForExport(QuerySystemRoleDTO query);

    List<SystemRole> listEnabledOrderedBySort();

    List<SystemRole> listByUserId(Long userId);

    long countEnabledByUserId(Long userId);
}
