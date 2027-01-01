package com.panda.security.permission;

import com.panda.system.infrastructure.security.permission.StpInterfaceImpl;
import com.panda.common.constant.CacheConstant;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.constant.MenuTypeEnum;
import com.panda.system.domain.entity.SystemMenu;
import com.panda.system.domain.vo.role.SystemRoleVO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.domain.repository.SystemMenuRepository;
import com.panda.system.application.service.SystemPermissionService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class StpInterfaceImplTest {

    private final SystemPermissionService permissions = mock(SystemPermissionService.class);
    private final SystemRoleService roles = mock(SystemRoleService.class);
    private final SystemMenuRepository menus = mock(SystemMenuRepository.class);
    private final SystemCacheService cache = mock(SystemCacheService.class);
    private final StpInterfaceImpl adapter = new StpInterfaceImpl(permissions, roles, menus, cache);

    @Test
    void unknownAndRemovedLoginDomainsNeverReceiveRolesOrDefaultProfilePermissions() {
        for (String domain : Arrays.asList(null, "", "admin", "user", "unknown")) {
            assertEquals(List.of(), adapter.getPermissionList(42L, domain));
            assertEquals(List.of(), adapter.getRoleList(42L, domain));
        }
        verifyNoInteractions(permissions, roles, menus, cache);
    }

    @Test
    void permissionsComeOnlyFromEnabledRolesAndEnabledButtonMenus() {
        usePermissionLoader();
        when(roles.getSystemRolesByUserId(42L)).thenReturn(List.of(
                role(1L, "operator", true), role(2L, "disabled", false)));
        when(permissions.queryRoleMenusByRoleIds(Set.of(1L))).thenReturn(Set.of(10L, 11L));
        when(menus.findByIds(Set.of(10L, 11L))).thenReturn(List.of(
                menu("system:user:querySystemUser", MenuTypeEnum.BUTTON, true),
                menu("system:user:querySystemUser", MenuTypeEnum.BUTTON, true),
                menu("system:user:deleteSystemUser", MenuTypeEnum.BUTTON, false),
                menu("system:menu:route", MenuTypeEnum.MENU, true),
                menu(" ", MenuTypeEnum.BUTTON, true),
                menu(null, MenuTypeEnum.BUTTON, true)));

        assertEquals(List.of("system:user:querySystemUser"),
                adapter.getPermissionList(42L, StpSystem.LOGIN_TYPE));

        verify(roles).getSystemRolesByUserId(42L);
        verify(permissions).queryRoleMenusByRoleIds(Set.of(1L));
        verify(cache).getOrLoad(eq(SystemBusinessCacheTypes.USER_PERMISSION_CODES), eq("system:42"),
                any(), eq(CacheConstant.CACHE_TTL_MEDIUM));
    }

    @Test
    void noEnabledRolesMeansNoImplicitProfileOrOtherPermissions() {
        usePermissionLoader();
        when(roles.getSystemRolesByUserId(42L)).thenReturn(List.of(role(1L, "disabled", false)));

        assertEquals(List.of(), adapter.getPermissionList(42L, StpSystem.LOGIN_TYPE));

        verifyNoInteractions(permissions, menus);
    }

    @Test
    void noAssignedMenusMeansNoImplicitProfileOrOtherPermissions() {
        usePermissionLoader();
        when(roles.getSystemRolesByUserId(42L)).thenReturn(List.of(role(1L, "operator", true)));
        when(permissions.queryRoleMenusByRoleIds(Set.of(1L))).thenReturn(Set.of());

        assertEquals(List.of(), adapter.getPermissionList(42L, StpSystem.LOGIN_TYPE));

        verifyNoInteractions(menus);
    }

    @Test
    void roleCodesAreEnabledDistinctAndNonBlank() {
        when(roles.getSystemRolesByUserId(42L)).thenReturn(List.of(
                role(1L, "operator", true), role(2L, "operator", true), role(3L, "disabled", false),
                role(4L, " ", true), role(5L, null, true)));

        assertEquals(List.of("operator"), adapter.getRoleList(42L, StpSystem.LOGIN_TYPE));

        verify(roles).getSystemRolesByUserId(42L);
        verifyNoInteractions(permissions, menus, cache);
    }

    @Test
    void lookupFailuresAndMalformedLoginIdsFailClosed() {
        usePermissionLoader();
        when(roles.getSystemRolesByUserId(42L)).thenThrow(new IllegalStateException("Role store unavailable"));

        assertEquals(List.of(), adapter.getPermissionList(42L, StpSystem.LOGIN_TYPE));
        assertEquals(List.of(), adapter.getRoleList(42L, StpSystem.LOGIN_TYPE));
        assertEquals(List.of(), adapter.getPermissionList("invalid", StpSystem.LOGIN_TYPE));
        assertEquals(List.of(), adapter.getRoleList("invalid", StpSystem.LOGIN_TYPE));
        verifyNoInteractions(permissions, menus);
    }

    private void usePermissionLoader() {
        doAnswer(invocation -> {
            SystemCacheService.Loader<?> loader = invocation.getArgument(2);
            return loader.load();
        }).when(cache).getOrLoad(eq(SystemBusinessCacheTypes.USER_PERMISSION_CODES), eq("system:42"),
                any(), eq(CacheConstant.CACHE_TTL_MEDIUM));
    }

    private static SystemRoleVO role(Long id, String code, boolean enabled) {
        return SystemRoleVO.builder().id(id).code(code).status(status(enabled)).build();
    }

    private static SystemMenu menu(String permission, MenuTypeEnum type, boolean enabled) {
        return SystemMenu.builder().permission(permission).type(type.getType()).status(status(enabled)).build();
    }

    private static int status(boolean enabled) {
        return (enabled ? CommonStatusEnum.ENABLE : CommonStatusEnum.DISABLE).getStatus();
    }
}
