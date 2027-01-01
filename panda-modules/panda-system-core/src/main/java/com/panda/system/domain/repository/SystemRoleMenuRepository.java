package com.panda.system.domain.repository;

import com.panda.framework.repository.Repository;
import com.panda.system.domain.entity.SystemRoleMenu;

import java.util.Collection;
import java.util.List;

/**
 * 角色-菜单关联仓储契约。
 */
public interface SystemRoleMenuRepository extends Repository<SystemRoleMenu> {

    List<Long> listMenuIdsByRoleIds(Collection<Long> roleIds);

    boolean deleteByMenuId(Long menuId);

    void deleteByRoleId(Long roleId);

    void deleteByRoleIds(Collection<Long> roleIds);

    boolean deleteByRoleIdAndMenuIds(Long roleId, Collection<Long> menuIds);
}
