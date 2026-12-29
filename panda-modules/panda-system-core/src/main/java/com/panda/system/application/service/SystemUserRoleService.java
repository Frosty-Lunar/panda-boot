package com.panda.system.application.service;

import com.panda.system.domain.entity.SystemUserRole;
import com.mybatisflex.core.service.IService;

import java.util.Collection;
import java.util.List;

public interface SystemUserRoleService extends IService<SystemUserRole> {

    void deleteListByRoleId(Long roleId);

    void deleteListByRoleIds(Collection<Long> roleIds);

    List<SystemUserRole> getRolesByUserId(Long userId);
}
