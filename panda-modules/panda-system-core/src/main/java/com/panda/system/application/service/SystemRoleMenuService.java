package com.panda.system.application.service;

import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface SystemRoleMenuService {

    Set<Long> getMenuIdsByRoleIds(Set<Long> roleIds);

    Boolean deleteByMenuId(Long menuId);

    void deleteListByRoleId(Long roleId);

    void deleteListByRoleIds(Collection<Long> roleIds);
}
