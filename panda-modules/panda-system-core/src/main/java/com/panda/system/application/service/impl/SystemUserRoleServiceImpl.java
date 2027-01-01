package com.panda.system.application.service.impl;

import com.panda.common.constant.CacheConstant;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemUserRoleService;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.system.domain.entity.SystemUserRole;
import com.panda.system.domain.repository.SystemUserRoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor(onConstructor_ = {@Lazy})
public class SystemUserRoleServiceImpl implements SystemUserRoleService {

    private final SystemUserRoleRepository systemUserRoleRepository;
    private final SystemCacheService systemCacheService;

    @Override
    public void deleteListByRoleId(Long roleId) {
        systemUserRoleRepository.deleteByRoleId(roleId);
    }

    @Override
    public void deleteListByRoleIds(Collection<Long> roleIds) {
        systemUserRoleRepository.deleteByRoleIds(roleIds);
    }

    @Override
    public List<Long> getUserIdsByRoleIds(Collection<Long> roleIds) {
        return systemUserRoleRepository.listUserIdsByRoleIds(roleIds);
    }

    @Override
    public List<SystemUserRole> getRolesByUserId(Long userId) {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.USER_ROLE_RELATIONS, String.valueOf(userId),
                () -> systemUserRoleRepository.listByUserId(userId),
                CacheConstant.CACHE_TTL_LONG
        );
    }
}
