package com.panda.system.application.service;

import com.panda.system.domain.dto.permission.AssignRoleMenuDTO;
import com.panda.system.domain.dto.permission.AssignUserRoleDTO;

import java.util.Set;

public interface SystemPermissionService {
    Set<Long> queryRoleMenus(Long roleId);

    Boolean assignRoleMenu(AssignRoleMenuDTO assignRoleMenuDTO);

    Set<Long> getUserRoles(Long userId);

    Boolean assignUserRole(AssignUserRoleDTO assignUserRoleDTO);

    Set<Long> queryRoleMenusByRoleIds(Set<Long> roleIds);
}
