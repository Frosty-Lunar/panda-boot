package com.panda.service.impl;

import com.panda.system.application.service.impl.SystemUserRoleServiceImpl;
import com.panda.common.constant.CacheConstant;
import com.panda.system.domain.entity.SystemUserRole;
import com.panda.system.domain.repository.SystemUserRoleRepository;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemUserRoleServiceImplTest {

    @Mock
    private SystemUserRoleRepository systemUserRoleRepository;
    @Mock
    private SystemCacheService systemCacheService;

    @Test
    void roleRelationsUseDedicatedPartitionAndCanonicalUserIdKey() {
        List<SystemUserRole> expected = List.of();
        when(systemCacheService.getOrLoad(
                eq(SystemBusinessCacheTypes.USER_ROLE_RELATIONS),
                eq("42"),
                any(SystemCacheService.Loader.class),
                eq(CacheConstant.CACHE_TTL_LONG)
        )).thenReturn(expected);

        List<SystemUserRole> result = new SystemUserRoleServiceImpl(systemUserRoleRepository, systemCacheService)
                .getRolesByUserId(42L);

        assertSame(expected, result);
        verify(systemCacheService).getOrLoad(
                eq(SystemBusinessCacheTypes.USER_ROLE_RELATIONS),
                eq("42"),
                any(SystemCacheService.Loader.class),
                eq(CacheConstant.CACHE_TTL_LONG)
        );
    }
}