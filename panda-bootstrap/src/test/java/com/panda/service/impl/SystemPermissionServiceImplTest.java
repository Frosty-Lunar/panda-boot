package com.panda.service.impl;

import com.panda.system.application.service.impl.SystemPermissionServiceImpl;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.exception.BusinessException;
import com.panda.security.auth.AuthenticationRevocationCoordinator;
import com.panda.system.domain.dto.permission.AssignRoleMenuDTO;
import com.panda.system.domain.dto.permission.AssignUserRoleDTO;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.entity.SystemUserRole;
import com.panda.system.domain.repository.SystemMenuRepository;
import com.panda.system.domain.repository.SystemRoleMenuRepository;
import com.panda.system.domain.repository.SystemRoleRepository;
import com.panda.system.domain.repository.SystemUserRoleRepository;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemRoleMenuService;
import com.panda.system.application.service.SystemUserRoleService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemPermissionServiceImplTest {

    private static final String ROLE_NOT_FOUND_MESSAGE = "分配的角色不存在或已删除！";
    private static final String MENU_NOT_AVAILABLE_MESSAGE = "分配的菜单节点不存在、已删除或已禁用！";

    @Mock
    private SystemUserRoleService systemUserRoleService;
    @Mock
    private SystemRoleMenuService systemRoleMenuService;
    @Mock
    private SystemMenuRepository systemMenuRepository;
    @Mock
    private SystemRoleRepository systemRoleRepository;
    @Mock
    private SystemRoleMenuRepository systemRoleMenuRepository;
    @Mock
    private SystemUserRoleRepository systemUserRoleRepository;
    @Mock
    private SystemCacheService systemCacheService;
    @Mock
    private SystemCacheInvalidationService systemCacheInvalidationService;

    @Mock
    private AuthenticationRevocationCoordinator revocations;

    @InjectMocks
    private SystemPermissionServiceImpl systemPermissionService;

    @Test
    void queryRoleMenusRejectsMissingRoleBeforeCacheLoad() {
        Long roleId = 42L;
        when(systemRoleRepository.findById(roleId)).thenReturn(null);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> systemPermissionService.queryRoleMenus(roleId)
        );

        assertEquals(ROLE_NOT_FOUND_MESSAGE, exception.getMessage());
        verifyNoInteractions(systemCacheService, systemRoleMenuService);
    }

    @Test
    void queryRoleMenusAllowsAnyExistingBackendRole() {
        Long roleId = 42L;
        SystemRole role = new SystemRole();
        role.setId(roleId);
        when(systemRoleRepository.findById(roleId)).thenReturn(role);
        when(systemCacheService.getOrLoad(eq(SystemBusinessCacheTypes.ROLE_MENUS), eq("42"), any(), anyLong()))
                .thenReturn(Set.of(10L, 11L));

        assertEquals(Set.of(10L, 11L), systemPermissionService.queryRoleMenus(roleId));

        verify(systemRoleRepository).findById(roleId);
        verifyNoInteractions(systemRoleMenuService);
    }

    @Test
    void assignUserRoleRejectsDisabledRoleBeforeAnyRoleRelationWrite() {
        Long userId = 100L;
        Long roleId = 42L;
        AssignUserRoleDTO dto = new AssignUserRoleDTO();
        dto.setUserId(userId);
        dto.setRoleIds(Set.of(roleId));
        SystemRole disabledRole = new SystemRole();
        disabledRole.setId(roleId);
        disabledRole.setStatus(CommonStatusEnum.DISABLE.getStatus());
        when(systemUserRoleRepository.listByUserId(userId)).thenReturn(java.util.List.of());
        when(systemRoleRepository.findByIds(Set.of(roleId))).thenReturn(java.util.List.of(disabledRole));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> systemPermissionService.assignUserRole(dto)
        );

        assertEquals("包含已停用角色，无法保存！", exception.getMessage());
        verifyNoInteractions(systemRoleMenuService, systemMenuRepository, systemCacheService, systemCacheInvalidationService);
    }

    @Test
    void assignRoleMenuFailsWithoutCacheInvalidationWhenCreatingRelationsFails() {
        Long roleId = 42L;
        AssignRoleMenuDTO dto = new AssignRoleMenuDTO();
        dto.setRoleId(roleId);
        dto.setMenuIds(Set.of(10L));
        SystemRole role = new SystemRole();
        when(systemRoleRepository.findById(roleId)).thenReturn(role);
        when(systemRoleMenuService.getMenuIdsByRoleIds(Set.of(roleId))).thenReturn(Set.of());
        when(systemMenuRepository.countEnabledByIds(any())).thenReturn(1L);
        when(systemRoleMenuRepository.saveBatch(any())).thenReturn(false);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> systemPermissionService.assignRoleMenu(dto));

        assertEquals("保存角色菜单关联失败！", exception.getMessage());
        verify(systemRoleMenuRepository).saveBatch(any());
        verify(systemRoleMenuRepository, never()).deleteByRoleIdAndMenuIds(anyLong(), any());
        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void assignUserRoleFailsWithoutCacheInvalidationWhenCreatingRelationsFails() {
        Long userId = 100L;
        Long roleId = 42L;
        AssignUserRoleDTO dto = new AssignUserRoleDTO();
        dto.setUserId(userId);
        dto.setRoleIds(Set.of(roleId));
        SystemRole role = new SystemRole();
        role.setId(roleId);
        role.setStatus(CommonStatusEnum.ENABLE.getStatus());
        when(systemUserRoleRepository.listByUserId(userId)).thenReturn(List.of());
        when(systemRoleRepository.findByIds(Set.of(roleId))).thenReturn(List.of(role));
        when(systemUserRoleRepository.saveBatch(any())).thenReturn(false);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> systemPermissionService.assignUserRole(dto));

        assertEquals("保存用户角色关联失败！", exception.getMessage());
        verify(systemUserRoleRepository).saveBatch(any());
        verify(systemUserRoleRepository, never()).deleteByUserIdAndRoleIds(anyLong(), any());
        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void assignUserRoleReplacesTheWholeRoleSet() {
        AssignUserRoleDTO dto = AssignUserRoleDTO.builder().userId(100L).roleIds(Set.of(2L, 3L)).build();
        when(systemUserRoleRepository.listByUserId(100L))
                .thenReturn(List.of(userRole(100L, 1L), userRole(100L, 2L)));
        when(systemRoleRepository.findByIds(Set.of(2L, 3L)))
                .thenReturn(List.of(enabledRole(2L), enabledRole(3L)));
        when(systemUserRoleRepository.saveBatch(any())).thenReturn(true);
        when(systemUserRoleRepository.deleteByUserIdAndRoleIds(anyLong(), any())).thenReturn(true);

        assertTrue(systemPermissionService.assignUserRole(dto));

        var order = inOrder(systemUserRoleRepository, systemCacheInvalidationService, revocations);
        order.verify(systemUserRoleRepository).listByUserId(100L);
        order.verify(systemUserRoleRepository).saveBatch(argThat(relations ->
                relations.size() == 1 && relations.iterator().next().getRoleId().equals(3L)
                        && relations.iterator().next().getUserId().equals(100L)));
        order.verify(systemUserRoleRepository).deleteByUserIdAndRoleIds(eq(100L),
                argThat(ids -> ids.size() == 1 && ids.iterator().next().equals(1L)));
        order.verify(systemCacheInvalidationService).invalidateUserRoles(100L);
        order.verify(revocations).revokeAccountAfterCommit(100L);
        verifyNoMoreInteractions(systemUserRoleRepository, systemCacheInvalidationService, revocations);
    }

    @Test
    void emptyUserRoleAssignmentClearsEveryExistingRoleWithoutScopeFiltering() {
        AssignUserRoleDTO dto = AssignUserRoleDTO.builder().userId(100L).roleIds(Set.of()).build();
        when(systemUserRoleRepository.listByUserId(100L))
                .thenReturn(List.of(userRole(100L, 1L), userRole(100L, 2L)));
        when(systemUserRoleRepository.deleteByUserIdAndRoleIds(anyLong(), any())).thenReturn(true);

        assertTrue(systemPermissionService.assignUserRole(dto));

        verify(systemUserRoleRepository, never()).saveBatch(any());
        verify(systemUserRoleRepository).deleteByUserIdAndRoleIds(eq(100L),
                argThat(ids -> ids.size() == 2 && ids.contains(1L) && ids.contains(2L)));
        verify(systemCacheInvalidationService).invalidateUserRoles(100L);
        verifyNoInteractions(systemRoleRepository);
    }

    @Test
    void missingAssignedRoleDoesNotWriteRelationsOrInvalidateCaches() {
        AssignUserRoleDTO dto = AssignUserRoleDTO.builder().userId(100L).roleIds(Set.of(404L)).build();
        when(systemUserRoleRepository.listByUserId(100L)).thenReturn(List.of());
        when(systemRoleRepository.findByIds(Set.of(404L))).thenReturn(List.of());

        BusinessException exception = assertThrows(BusinessException.class,
                () -> systemPermissionService.assignUserRole(dto));

        assertEquals("存在无效角色，无法分配！", exception.getMessage());
        verify(systemUserRoleRepository, never()).saveBatch(any());
        verify(systemUserRoleRepository, never()).deleteByUserIdAndRoleIds(anyLong(), any());
        verifyNoInteractions(systemCacheInvalidationService);
    }

    @Test
    void roleReplacementRunsInATransaction() throws Exception {
        var transaction = SystemPermissionServiceImpl.class.getMethod("assignUserRole", AssignUserRoleDTO.class)
                .getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        org.junit.jupiter.api.Assertions.assertNotNull(transaction);
        assertEquals(Exception.class, transaction.rollbackFor()[0]);
    }

    @Test
    void invalidUserRoleIdsFailBeforeReadingRelations() {
        AssignUserRoleDTO dto = AssignUserRoleDTO.builder().userId(100L).roleIds(Set.of(0L)).build();

        BusinessException exception = assertThrows(BusinessException.class,
                () -> systemPermissionService.assignUserRole(dto));

        assertEquals("待操作ID必须为正整数", exception.getMessage());
        verifyNoInteractions(systemRoleRepository,
                systemCacheInvalidationService);
    }

    @Test
    void assignRoleMenuRejectsInvalidIdsBeforeAnyPersistenceLookup() {
        AssignRoleMenuDTO invalidIds = new AssignRoleMenuDTO();
        invalidIds.setRoleId(42L);
        invalidIds.setMenuIds(Set.of(0L));

        BusinessException invalidId = assertThrows(
                BusinessException.class,
                () -> systemPermissionService.assignRoleMenu(invalidIds)
        );
        assertEquals("待操作ID必须为正整数", invalidId.getMessage());
        verifyNoInteractions(systemRoleRepository, systemRoleMenuService, systemMenuRepository, systemCacheInvalidationService);
    }

    @Test
    void assignRoleMenuRejectsOversizedCollectionsBeforeAnyPersistenceLookup() {
        AssignRoleMenuDTO oversized = new AssignRoleMenuDTO();
        oversized.setRoleId(42L);
        oversized.setMenuIds(java.util.stream.LongStream.rangeClosed(1, 1_001)
                .boxed().collect(Collectors.toCollection(LinkedHashSet::new)));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> systemPermissionService.assignRoleMenu(oversized)
        );
        assertEquals("单次最多操作1000条记录", exception.getMessage());
        verifyNoInteractions(systemRoleRepository, systemRoleMenuService, systemMenuRepository, systemCacheInvalidationService);
    }

    @Test
    void assignRoleMenuRejectsMissingRoleWithoutRoleMenuWriteOrCacheInvalidation() {
        Long roleId = 42L;
        AssignRoleMenuDTO dto = new AssignRoleMenuDTO();
        dto.setRoleId(roleId);
        dto.setMenuIds(Set.of(10L, 11L));
        when(systemRoleRepository.findById(roleId)).thenReturn(null);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> systemPermissionService.assignRoleMenu(dto)
        );

        assertEquals(ROLE_NOT_FOUND_MESSAGE, exception.getMessage());
        verifyNoInteractions(systemRoleMenuService, systemMenuRepository, systemCacheInvalidationService);
    }

    @Test
    void assignRoleMenuAllowsAnyExistingRoleAndRetainsExistingMenuRelations() {
        Long roleId = 42L;
        AssignRoleMenuDTO dto = new AssignRoleMenuDTO();
        dto.setRoleId(roleId);
        dto.setMenuIds(Set.of(10L, 11L));
        SystemRole role = new SystemRole();
        when(systemRoleRepository.findById(roleId)).thenReturn(role);
        when(systemRoleMenuService.getMenuIdsByRoleIds(Set.of(roleId))).thenReturn(Set.of(10L));
        when(systemMenuRepository.countEnabledByIds(any())).thenReturn(2L);
        when(systemRoleMenuRepository.saveBatch(any())).thenReturn(true);

        assertTrue(systemPermissionService.assignRoleMenu(dto));

        verify(systemRoleMenuRepository).saveBatch(argThat(relations ->
                relations.size() == 1 && relations.iterator().next().getMenuId().equals(11L)
                        && relations.iterator().next().getRoleId().equals(roleId)));
        verify(systemRoleMenuRepository, never()).deleteByRoleIdAndMenuIds(anyLong(), any());
        verify(systemCacheInvalidationService).invalidateRoleMenus(roleId);
    }

    private static SystemUserRole userRole(Long userId, Long roleId) {
        SystemUserRole relation = new SystemUserRole();
        relation.setUserId(userId);
        relation.setRoleId(roleId);
        return relation;
    }

    private static SystemRole enabledRole(Long roleId) {
        SystemRole role = new SystemRole();
        role.setId(roleId);
        role.setStatus(CommonStatusEnum.ENABLE.getStatus());
        return role;
    }

    @Test
    void assignRoleMenuRejectsMissingOrDisabledMenuWithoutRoleMenuWriteOrCacheInvalidation() {
        Long roleId = 42L;
        Set<Long> menuIds = Set.of(10L, 11L);
        AssignRoleMenuDTO dto = new AssignRoleMenuDTO();
        dto.setRoleId(roleId);
        dto.setMenuIds(menuIds);
        SystemRole role = new SystemRole();
        when(systemRoleRepository.findById(roleId)).thenReturn(role);
        when(systemRoleMenuService.getMenuIdsByRoleIds(Set.of(roleId))).thenReturn(Set.of());
        when(systemMenuRepository.countEnabledByIds(any())).thenReturn(1L);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> systemPermissionService.assignRoleMenu(dto)
        );

        assertEquals(MENU_NOT_AVAILABLE_MESSAGE, exception.getMessage());
        verify(systemMenuRepository).countEnabledByIds(argThat(ids -> ids.contains(10L) && ids.contains(11L)));
        verify(systemRoleMenuService).getMenuIdsByRoleIds(Set.of(roleId));
        verifyNoMoreInteractions(systemRoleMenuService);
        verifyNoInteractions(systemCacheInvalidationService);
    }
}
