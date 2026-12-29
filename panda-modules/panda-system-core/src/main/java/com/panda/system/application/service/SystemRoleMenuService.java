package com.panda.system.application.service;

import com.panda.system.domain.entity.SystemRoleMenu;
import com.mybatisflex.core.service.IService;

import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface SystemRoleMenuService extends IService<SystemRoleMenu> {

    Set<Long> getMenuIdsByRoleIds(Set<Long> roleIds);

    Boolean deleteByMenuId(Long menuId);

    void deleteListByRoleId(Long roleId);

    void deleteListByRoleIds(Collection<Long> roleIds);
}
