package com.panda.system.application.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.panda.system.domain.entity.SystemUserRole;
import com.panda.system.infrastructure.persistence.mapper.SystemUserRoleMapper;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemUserRoleService;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import com.panda.common.constant.CacheConstant;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;

import java.util.Collection;
import java.util.List;

import static com.panda.system.domain.entity.table.SystemUserRoleTableDef.SYSTEM_USER_ROLE;

@Slf4j
@Service
@RequiredArgsConstructor(onConstructor_ = {@Lazy})
public class SystemUserRoleServiceImpl extends ServiceImpl<SystemUserRoleMapper, SystemUserRole> implements SystemUserRoleService {

    private final SystemCacheService systemCacheService;

    @Override
    public void deleteListByRoleId(Long roleId) {
        remove(SYSTEM_USER_ROLE.ROLE_ID.eq(roleId));
    }

    @Override
    public void deleteListByRoleIds(Collection<Long> roleIds) {
        if (CollUtil.isEmpty(roleIds)) {
            return;
        }
        remove(SYSTEM_USER_ROLE.ROLE_ID.in(roleIds));
    }

    @Override
    public List<SystemUserRole> getRolesByUserId(Long userId) {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.USER_ROLE_RELATIONS, String.valueOf(userId),
                () -> list(SYSTEM_USER_ROLE.USER_ID.eq(userId)),
                CacheConstant.CACHE_TTL_LONG
        );
    }
}
