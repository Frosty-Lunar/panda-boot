package com.panda.system.application.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.collection.CollectionUtil;
import com.panda.common.constant.CacheConstant;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.util.CollectionUtils;
import com.panda.common.util.ThrowUtil;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemPermissionService;
import com.panda.system.application.service.SystemRoleMenuService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.SystemUserRoleService;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.system.domain.dto.permission.AssignRoleMenuDTO;
import com.panda.system.domain.dto.permission.AssignUserRoleDTO;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.entity.SystemRoleMenu;
import com.panda.system.domain.entity.SystemUserRole;
import com.panda.system.domain.repository.SystemMenuRepository;
import com.panda.system.domain.repository.SystemRoleMenuRepository;
import com.panda.system.domain.repository.SystemRoleRepository;
import com.panda.system.domain.repository.SystemUserRoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.panda.security.auth.AuthenticationRevocationCoordinator;

import static com.panda.common.util.CollectionUtils.convertSet;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemPermissionServiceImpl implements SystemPermissionService {
    private final AuthenticationRevocationCoordinator revocations;
    private final SystemUserRoleService systemUserRoleService;
    private final SystemRoleMenuService systemRoleMenuService;
    private final SystemRoleService systemRoleService;
    private final SystemCacheService systemCacheService;
    private final SystemCacheInvalidationService systemCacheInvalidationService;
    private final SystemMenuRepository systemMenuRepository;
    private final SystemRoleMenuRepository systemRoleMenuRepository;
    private final SystemUserRoleRepository systemUserRoleRepository;
    private final SystemRoleRepository systemRoleRepository;

    @Override
    public Set<Long> queryRoleMenus(Long roleId) {
        requireRoleAllowsMenuAssignment(roleId);
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.ROLE_MENUS, String.valueOf(roleId),
                () -> systemRoleMenuService.getMenuIdsByRoleIds(Collections.singleton(roleId)),
                CacheConstant.CACHE_TTL_LONG
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean assignRoleMenu(AssignRoleMenuDTO assignRoleMenuDTO) {
        Long roleId = assignRoleMenuDTO.getRoleId();
        Set<Long> menuIdList = normalizeOptionalBatchIds(assignRoleMenuDTO.getMenuIds());
        requireRoleAllowsMenuAssignment(roleId);
        // 获得角色拥有菜单编号
        Set<Long> menuIds = systemRoleMenuService.getMenuIdsByRoleIds(Collections.singleton(roleId));
        if (CollUtil.isNotEmpty(menuIdList)) {
            long validCount = systemMenuRepository.countEnabledByIds(menuIdList);
            ThrowUtil.throwIf(validCount != menuIdList.size(), "分配的菜单节点不存在、已删除或已禁用！");
        }
        // 计算新增和删除的菜单编号
        Collection<Long> createMenuIds = CollUtil.subtract(menuIdList, menuIds);
        Collection<Long> deleteMenuIds = CollUtil.subtract(menuIds, menuIdList);
        // 执行新增和删除。对于已经授权的菜单，不用做任何处理
        if (CollUtil.isNotEmpty(createMenuIds)) {
            boolean saved = systemRoleMenuRepository.saveBatch(CollectionUtils.convertList(createMenuIds, menuId -> {
                SystemRoleMenu systemRoleMenu = new SystemRoleMenu();
                systemRoleMenu.setRoleId(roleId);
                systemRoleMenu.setMenuId(menuId);
                return systemRoleMenu;
            }));
            ThrowUtil.throwIf(!saved, "保存角色菜单关联失败！");
        }
        if (CollUtil.isNotEmpty(deleteMenuIds)) {
            boolean removed = systemRoleMenuRepository.deleteByRoleIdAndMenuIds(roleId, deleteMenuIds);
            ThrowUtil.throwIf(!removed, "删除角色菜单关联失败！");
        }
        log.info("角色菜单分配完成，角色ID: {}, 新增菜单: {}, 删除菜单: {}",
                roleId, createMenuIds.size(), deleteMenuIds.size());
        systemCacheInvalidationService.invalidateRoleMenus(roleId);
        return true;
    }

    @Override
    public Set<Long> getUserRoles(Long userId) {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.USER_ROLE_IDS, String.valueOf(userId),
                () -> convertSet(systemUserRoleRepository.listByUserId(userId), SystemUserRole::getRoleId),
                CacheConstant.CACHE_TTL_LONG
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean assignUserRole(AssignUserRoleDTO assignUserRoleDTO) {
        Set<Long> roleIdList = normalizeOptionalBatchIds(assignUserRoleDTO.getRoleIds());
        Long userId = assignUserRoleDTO.getUserId();

        Set<Long> dbRoleIds = convertSet(systemUserRoleRepository.listByUserId(userId), SystemUserRole::getRoleId);
        if (CollUtil.isNotEmpty(roleIdList)) {
            List<SystemRole> targetRoles = systemRoleRepository.findByIds(roleIdList);
            ThrowUtil.throwIf(targetRoles.size() != roleIdList.size(), "存在无效角色，无法分配！");
            boolean hasDisabledRole = targetRoles.stream()
                    .anyMatch(role -> !CommonStatusEnum.isEnable(role.getStatus()));
            ThrowUtil.throwIf(hasDisabledRole, "包含已停用角色，无法保存！");
        }

        Collection<Long> addRoleIds = CollUtil.subtract(roleIdList, dbRoleIds);
        Collection<Long> deleteRoleIds = CollUtil.subtract(dbRoleIds, roleIdList);
        if (!CollectionUtil.isEmpty(addRoleIds)) {
            boolean saved = systemUserRoleRepository.saveBatch(CollectionUtils.convertList(addRoleIds, roleId -> {
                SystemUserRole systemUserRole = new SystemUserRole();
                systemUserRole.setUserId(userId);
                systemUserRole.setRoleId(roleId);
                return systemUserRole;
            }));
            ThrowUtil.throwIf(!saved, "保存用户角色关联失败！");
        }
        if (!CollectionUtil.isEmpty(deleteRoleIds)) {
            boolean removed = systemUserRoleRepository.deleteByUserIdAndRoleIds(userId, deleteRoleIds);
            ThrowUtil.throwIf(!removed, "删除用户角色关联失败！");
        }
        log.info("用户角色分配完成，用户ID: {}, 新增角色: {}, 删除角色: {}",
                userId, addRoleIds.size(), deleteRoleIds.size());
        systemCacheInvalidationService.invalidateUserRoles(userId);
        if (!addRoleIds.isEmpty() || !deleteRoleIds.isEmpty()) {
            revocations.revokeAccountAfterCommit(userId);
        }
        return true;
    }

    @Override
    public Set<Long> queryRoleMenusByRoleIds(Set<Long> roleIds) {
        if (CollUtil.isEmpty(roleIds)) {
            return Collections.emptySet();
        }
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.ROLE_MENUS, buildRoleMenusCacheKey(roleIds),
                () -> systemRoleMenuService.getMenuIdsByRoleIds(roleIds),
                CacheConstant.CACHE_TTL_LONG
        );
    }

    /**
     * Empty collections intentionally mean clearing all assignments. Non-empty collections follow
     * the same size, null and positive-ID rules as other batch operations, including for internal callers.
     */
    private Set<Long> normalizeOptionalBatchIds(Set<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptySet();
        }
        return new LinkedHashSet<>(CollectionUtils.normalizeBatchIds(ids));
    }

    private SystemRole requireRoleExists(Long roleId) {
        SystemRole role = systemRoleRepository.findById(roleId);
        ThrowUtil.throwIf(role == null, "分配的角色不存在或已删除！");
        return role;
    }

    private void requireRoleAllowsMenuAssignment(Long roleId) {
        requireRoleExists(roleId);
    }

    private String buildRoleMenusCacheKey(Set<Long> roleIds) {
        return "roles:" + roleIds.stream()
                .sorted()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
    }
}
