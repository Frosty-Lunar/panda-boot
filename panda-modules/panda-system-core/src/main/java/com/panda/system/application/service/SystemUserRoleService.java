package com.panda.system.application.service;

import com.panda.system.domain.entity.SystemUserRole;

import java.util.Collection;
import java.util.List;

public interface SystemUserRoleService {

    void deleteListByRoleId(Long roleId);

    void deleteListByRoleIds(Collection<Long> roleIds);

    List<SystemUserRole> getRolesByUserId(Long userId);

    /** 持有任一指定角色的账号 ID。 */
    List<Long> getUserIdsByRoleIds(Collection<Long> roleIds);
}
