package com.panda.system.domain.repository;

import com.panda.framework.repository.Repository;
import com.panda.system.domain.dto.menu.QuerySystemMenuDTO;
import com.panda.system.domain.entity.SystemMenu;

import java.util.Collection;
import java.util.List;

/**
 * 系统菜单仓储契约。
 */
public interface SystemMenuRepository extends Repository<SystemMenu> {

    List<SystemMenu> listByQuery(QuerySystemMenuDTO dto);

    boolean existsByName(String name, Long excludeId);

    boolean existsByComponentName(String componentName, Long excludeId);

    boolean existsById(Long id);

    boolean existsByParentId(Long parentId);

    List<SystemMenu> listByIdsIn(Collection<Long> ids);

    long countEnabledByIds(Collection<Long> ids);
}
