package com.panda.system.application.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.collection.CollectionUtil;
import com.panda.common.constant.CacheConstant;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.system.domain.dto.permission.AssignRoleMenuDTO;
import com.panda.system.domain.dto.permission.AssignUserRoleDTO;
import com.panda.system.domain.entity.SystemRole;
import com.panda.system.domain.entity.SystemRoleMenu;
import com.panda.system.domain.entity.SystemUserRole;
import com.panda.system.application.service.SystemMenuService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemPermissionService;
import com.panda.system.application.service.SystemRoleMenuService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemUserRoleService;
import com.panda.common.util.CollectionUtils;
import com.panda.common.util.ThrowUtil;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

import static com.panda.system.domain.entity.table.SystemMenuTableDef.SYSTEM_MENU;
import static com.panda.system.domain.entity.table.SystemRoleMenuTableDef.SYSTEM_ROLE_MENU;
import static com.panda.system.domain.entity.table.SystemUserRoleTableDef.SYSTEM_USER_ROLE;
import static com.panda.common.util.CollectionUtils.convertSet;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemPermissionServiceImpl implements SystemPermissionService {
    private final SystemUserRoleService systemUserRoleService;
    private final SystemRoleMenuService systemRoleMenuService;
    private final SystemMenuService systemMenuService;
    private final SystemRoleService systemRoleService;
    private final SystemCacheService systemCacheService;
    private final SystemCacheInvalidationService systemCacheInvalidationService;
    private final com.panda.system.application.service.SystemAccountSecurityService accountSecurityService;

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
            long validCount = systemMenuService.count(QueryWrapper.create()
                    .where(SYSTEM_MENU.ID.in(menuIdList))
                    .where(SYSTEM_MENU.STATUS.eq(CommonStatusEnum.ENABLE.getStatus())));
            ThrowUtil.throwIf(validCount != menuIdList.size(), "分配的菜单节点不存在、已删除或已禁用！");
        }
        // 计算新增和删除的菜单编号
        Collection<Long> createMenuIds = CollUtil.subtract(menuIdList, menuIds);
        Collection<Long> deleteMenuIds = CollUtil.subtract(menuIds, menuIdList);
        // 执行新增和删除。对于已经授权的菜单，不用做任何处理
        if (CollUtil.isNotEmpty(createMenuIds)) {
            boolean saved = systemRoleMenuService.saveBatch(CollectionUtils.convertList(createMenuIds, menuId -> {
                SystemRoleMenu systemRoleMenu = new SystemRoleMenu();
                systemRoleMenu.setRoleId(roleId);
                systemRoleMenu.setMenuId(menuId);
                return systemRoleMenu;
            }));
            ThrowUtil.throwIf(!saved, "保存角色菜单关联失败！");
        }
        if (CollUtil.isNotEmpty(deleteMenuIds)) {
            boolean removed = systemRoleMenuService.remove(
                    SYSTEM_ROLE_MENU.ROLE_ID.eq(roleId).and(SYSTEM_ROLE_MENU.MENU_ID.in(deleteMenuIds)));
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
                () -> {
                    var queryWrapper = QueryWrapper.create()
                            .select(SYSTEM_USER_ROLE.ROLE_ID)
                            .from(SYSTEM_USER_ROLE)
                            .where(SYSTEM_USER_ROLE.USER_ID.eq(userId));
                    return convertSet(systemUserRoleService.list(queryWrapper), SystemUserRole::getRoleId);
                },
                CacheConstant.CACHE_TTL_LONG
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean assignUserRole(AssignUserRoleDTO assignUserRoleDTO) {
        Set<Long> roleIdList = normalizeOptionalBatchIds(assignUserRoleDTO.getRoleIds());
        // 先锁定账号并推进版本，与角色关系变更在同一事务中提交。
        accountSecurityService.advanceVersion(assignUserRoleDTO.getUserId());

        Set<Long> dbRoleIds = convertSet(systemUserRoleService.getRolesByUserId(assignUserRoleDTO.getUserId()),
                SystemUserRole::getRoleId);
        if (CollUtil.isNotEmpty(roleIdList)) {
            List<SystemRole> targetRoles = systemRoleService.listByIds(roleIdList);
            ThrowUtil.throwIf(targetRoles.size() != roleIdList.size(), "存在无效角色，无法分配！");
            boolean hasDisabledRole = targetRoles.stream()
                    .anyMatch(role -> !CommonStatusEnum.isEnable(role.getStatus()));
            ThrowUtil.throwIf(hasDisabledRole, "包含已停用角色，无法保存！");
        }

        Collection<Long> addRoleIds = CollUtil.subtract(roleIdList, dbRoleIds);
        Collection<Long> deleteRoleIds = CollUtil.subtract(dbRoleIds, roleIdList);
        if (!CollectionUtil.isEmpty(addRoleIds)) {
            boolean saved = systemUserRoleService.saveBatch(CollectionUtils.convertList(addRoleIds, roleId -> {
                SystemUserRole systemUserRole = new SystemUserRole();
                systemUserRole.setUserId(assignUserRoleDTO.getUserId());
                systemUserRole.setRoleId(roleId);
                return systemUserRole;
            }));
            ThrowUtil.throwIf(!saved, "保存用户角色关联失败！");
        }
        if (!CollectionUtil.isEmpty(deleteRoleIds)) {
            boolean removed = systemUserRoleService.remove(SYSTEM_USER_ROLE.USER_ID.eq(assignUserRoleDTO.getUserId())
                    .and(SYSTEM_USER_ROLE.ROLE_ID.in(deleteRoleIds)));
            ThrowUtil.throwIf(!removed, "删除用户角色关联失败！");
        }
        log.info("用户角色分配完成，用户ID: {}, 新增角色: {}, 删除角色: {}",
                assignUserRoleDTO.getUserId(), addRoleIds.size(), deleteRoleIds.size());
        systemCacheInvalidationService.invalidateUserRoles(assignUserRoleDTO.getUserId());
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
        SystemRole role = systemRoleService.getById(roleId);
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
