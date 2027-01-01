package com.panda.system.domain.repository;

import com.panda.framework.repository.Repository;
import com.panda.system.domain.entity.SystemUserRole;

import java.util.Collection;
import java.util.List;

/**
 * 用户-角色关联仓储契约。
 */
public interface SystemUserRoleRepository extends Repository<SystemUserRole> {

    List<SystemUserRole> listByUserId(Long userId);
    /** 持有任一指定角色的账号 ID；角色变更后用于定位需要重新登录的账号。 */
    List<Long> listUserIdsByRoleIds(Collection<Long> roleIds);

    void deleteByRoleId(Long roleId);

    void deleteByRoleIds(Collection<Long> roleIds);

    boolean deleteByUserIdAndRoleIds(Long userId, Collection<Long> roleIds);

    void deleteByUserId(Long userId);

    void deleteByUserIds(Collection<Long> userIds);
}
