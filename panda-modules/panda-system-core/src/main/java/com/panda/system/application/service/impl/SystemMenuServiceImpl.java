package com.panda.system.application.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.constant.CacheConstant;
import com.panda.system.application.service.cache.SystemBusinessCacheTypes;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.constant.MenuTypeEnum;
import com.panda.common.holder.GlobalUserHolder;
import com.panda.system.domain.convert.SystemMenuConvert;
import com.panda.system.domain.dto.menu.AddSystemMenuDTO;
import com.panda.system.domain.dto.menu.QuerySystemMenuDTO;
import com.panda.system.domain.dto.menu.UpdateSystemMenuDTO;
import com.panda.system.domain.entity.SystemMenu;
import com.panda.system.domain.vo.menu.FindSystemMenuVO;
import com.panda.system.domain.vo.menu.GetSystemMenuTreeVO;
import com.panda.system.domain.vo.menu.QuerySystemMenuVO;
import com.panda.system.domain.vo.role.SystemRoleVO;
import com.panda.system.infrastructure.persistence.mapper.SystemMenuMapper;
import com.panda.system.application.service.SystemMenuService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemRoleMenuService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.common.util.ThrowUtil;
import com.panda.common.util.UrlValidationUtils;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static com.panda.common.constant.CommonConstant.ID_ROOT;
import static com.panda.system.domain.entity.table.SystemMenuTableDef.SYSTEM_MENU;
import static com.panda.common.util.CollectionUtils.convertMap;
import static com.panda.common.util.CollectionUtils.filterList;

@Service
@Slf4j
@RequiredArgsConstructor
public class SystemMenuServiceImpl extends ServiceImpl<SystemMenuMapper, SystemMenu> implements SystemMenuService {
    private final SystemRoleMenuService systemRoleMenuService;
    private final SystemRoleService systemRoleService;
    private final SystemCacheService systemCacheService;
    private final SystemCacheInvalidationService systemCacheInvalidationService;

    @Override
    public List<GetSystemMenuTreeVO> getSystemMenuTree() {
        Long userId = GlobalUserHolder.getUserId();
        ThrowUtil.throwIfEmpty(userId, "用户未登录或登录状态已失效");
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.USER_MENU_TREE, "system:" + userId,
                () -> buildMenuTree(listUserMenus(userId)),
                CacheConstant.CACHE_TTL_LONG
        );
    }

    @Override
    public List<QuerySystemMenuVO> querySystemMenu(QuerySystemMenuDTO querySystemMenuDTO) {
        if (querySystemMenuDTO.getName() != null && querySystemMenuDTO.getName().length() >= 10) {
            return directQueryMenu(querySystemMenuDTO);
        }
        String cacheKey = buildMenuQueryCacheKey(querySystemMenuDTO);
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.MENU_LIST_ENABLED, cacheKey,
                () -> directQueryMenu(querySystemMenuDTO),
                CacheConstant.CACHE_TTL_LONG
        );
    }

    private List<QuerySystemMenuVO> directQueryMenu(QuerySystemMenuDTO dto) {
        var queryWrapper = QueryWrapper.create()
                .select(SYSTEM_MENU.ALL_COLUMNS)
                .from(SYSTEM_MENU)
                .where(SYSTEM_MENU.NAME.like(dto.getName()).when(StrUtil.isNotEmpty(dto.getName())))
                .where(SYSTEM_MENU.STATUS.eq(dto.getStatus()).when(ObjUtil.isNotEmpty(dto.getStatus())))
                .orderBy(SYSTEM_MENU.PARENT_ID, true)
                .orderBy(SYSTEM_MENU.SORT, true);
        return SystemMenuConvert.INSTANCE.toQueryVOList(list(queryWrapper));
    }

    private String buildMenuQueryCacheKey(QuerySystemMenuDTO dto) {
        return Objects.toString(dto.getName(), "") + ":" + Objects.toString(dto.getStatus(), "all");
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean addSystemMenu(AddSystemMenuDTO addSystemMenuDTO) {
        validateMenu(addSystemMenuDTO.getParentId(), null, addSystemMenuDTO.getType(), addSystemMenuDTO.getPath(), addSystemMenuDTO.getPermission(), addSystemMenuDTO.getRedirect(), addSystemMenuDTO.getActivePath(), addSystemMenuDTO.getLink(), addSystemMenuDTO.getIframeSrc());
        validateMenuName(addSystemMenuDTO.getName(), null);
        validateComponentName(addSystemMenuDTO.getComponentName(), null);
        SystemMenu systemMenu = SystemMenuConvert.INSTANCE.toEntity(addSystemMenuDTO);
        initMenuProperty(systemMenu);
        boolean result = save(systemMenu);
        if (result) {
            systemCacheInvalidationService.invalidateMenuCreated();
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateSystemMenu(UpdateSystemMenuDTO updateSystemMenuDTO) {
        ThrowUtil.throwIf(!exists(SYSTEM_MENU.ID.eq(updateSystemMenuDTO.getId())), "菜单不存在，无法编辑！");
        validateMenu(updateSystemMenuDTO.getParentId(), updateSystemMenuDTO.getId(), updateSystemMenuDTO.getType(), updateSystemMenuDTO.getPath(), updateSystemMenuDTO.getPermission(), updateSystemMenuDTO.getRedirect(), updateSystemMenuDTO.getActivePath(), updateSystemMenuDTO.getLink(), updateSystemMenuDTO.getIframeSrc());
        validateMenuName(updateSystemMenuDTO.getName(), updateSystemMenuDTO.getId());
        validateComponentName(updateSystemMenuDTO.getComponentName(), updateSystemMenuDTO.getId());
        SystemMenu systemMenu = SystemMenuConvert.INSTANCE.toEntity(updateSystemMenuDTO);
        initMenuProperty(systemMenu);
        boolean result = updateById(systemMenu);
        if (result) {
            systemCacheInvalidationService.invalidateMenuUpdated(updateSystemMenuDTO.getId());
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteSystemMenu(Long id) {
        ThrowUtil.throwIf(exists(SYSTEM_MENU.PARENT_ID.eq(id)), "该菜单下有子节点，请先删除子节点！");
        ThrowUtil.throwIf(!exists(SYSTEM_MENU.ID.eq(id)), "该菜单不存在！");
        boolean result = removeById(id);
        if (result) {
            systemRoleMenuService.deleteByMenuId(id);
            systemCacheInvalidationService.invalidateMenuDeleted(id);
        }
        return result;
    }

    @Override
    public FindSystemMenuVO findSystemMenu(Long id) {
        return systemCacheService.getOrLoad(SystemBusinessCacheTypes.MENU_INFO, String.valueOf(id),
                () -> SystemMenuConvert.INSTANCE.toFindVO(getById(id)),
                CacheConstant.CACHE_TTL_LONG
        );
    }

    private List<SystemMenu> listUserMenus(Long userId) {
        List<SystemRoleVO> roles = systemRoleService.getSystemRolesByUserId(userId).stream()
                .filter(role -> CommonStatusEnum.isEnable(role.getStatus()))
                .toList();
        if (CollUtil.isEmpty(roles)) {
            return Collections.emptyList();
        }
        Set<Long> roleIds = roles.stream().map(SystemRoleVO::getId).collect(Collectors.toSet());
        Set<Long> menuIds = systemRoleMenuService.getMenuIdsByRoleIds(roleIds);
        if (CollUtil.isEmpty(menuIds)) {
            return Collections.emptyList();
        }
        List<SystemMenu> systemMenus = appendParentMenus(listByIds(menuIds));
        return filterDisableMenus(systemMenus);
    }

    private List<SystemMenu> appendParentMenus(List<SystemMenu> systemMenus) {
        if (CollUtil.isEmpty(systemMenus)) {
            return Collections.emptyList();
        }
        Map<Long, SystemMenu> menuMap = new LinkedHashMap<>();
        systemMenus.forEach(menu -> menuMap.put(menu.getId(), menu));
        Set<Long> queriedParentIds = new HashSet<>();
        Set<Long> pendingParentIds = collectMissingParentIds(menuMap.values(), menuMap, queriedParentIds);
        while (CollUtil.isNotEmpty(pendingParentIds)) {
            queriedParentIds.addAll(pendingParentIds);
            List<SystemMenu> parentMenus = list(QueryWrapper.create().where(SYSTEM_MENU.ID.in(pendingParentIds)));
            if (CollUtil.isEmpty(parentMenus)) {
                break;
            }
            parentMenus.stream()
                    .filter(Objects::nonNull)
                    .filter(menu -> menu.getId() != null)
                    .forEach(menu -> menuMap.putIfAbsent(menu.getId(), menu));
            pendingParentIds = collectMissingParentIds(parentMenus, menuMap, queriedParentIds);
        }
        return new ArrayList<>(menuMap.values());
    }

    private Set<Long> collectMissingParentIds(Iterable<SystemMenu> systemMenus, Map<Long, SystemMenu> menuMap,
                                              Set<Long> queriedParentIds) {
        Set<Long> parentIds = new HashSet<>();
        for (SystemMenu menu : systemMenus) {
            if (menu == null) {
                continue;
            }
            Long parentId = menu.getParentId();
            if (parentId != null && !ID_ROOT.equals(parentId)
                    && !menuMap.containsKey(parentId) && !queriedParentIds.contains(parentId)) {
                parentIds.add(parentId);
            }
        }
        return parentIds;
    }

    private void initMenuProperty(SystemMenu systemMenu) {
        systemMenu.setPermission(StrUtil.trimToNull(systemMenu.getPermission()));
        systemMenu.setPath(StrUtil.blankToDefault(systemMenu.getPath(), ""));
        systemMenu.setIcon(StrUtil.blankToDefault(systemMenu.getIcon(), ""));
        systemMenu.setComponent(StrUtil.blankToDefault(systemMenu.getComponent(), ""));
        systemMenu.setComponentName(StrUtil.blankToDefault(systemMenu.getComponentName(), ""));
        systemMenu.setRedirect(StrUtil.trimToNull(systemMenu.getRedirect()));
        systemMenu.setActivePath(StrUtil.trimToNull(systemMenu.getActivePath()));
        systemMenu.setLink(StrUtil.trimToNull(systemMenu.getLink()));
        systemMenu.setIframeSrc(StrUtil.trimToNull(systemMenu.getIframeSrc()));
        systemMenu.setBadge(StrUtil.trimToNull(systemMenu.getBadge()));
        systemMenu.setBadgeType(StrUtil.trimToNull(systemMenu.getBadgeType()));
        systemMenu.setVisible(ObjUtil.defaultIfNull(systemMenu.getVisible(), Boolean.TRUE));
        systemMenu.setKeepAlive(ObjUtil.defaultIfNull(systemMenu.getKeepAlive(), Boolean.FALSE));
        systemMenu.setAffix(ObjUtil.defaultIfNull(systemMenu.getAffix(), Boolean.FALSE));
        systemMenu.setHideBreadcrumb(ObjUtil.defaultIfNull(systemMenu.getHideBreadcrumb(), Boolean.FALSE));
        systemMenu.setAlwaysShow(ObjUtil.defaultIfNull(systemMenu.getAlwaysShow(), Boolean.TRUE));
        if (MenuTypeEnum.DIR.getType().equals(systemMenu.getType())) {
            systemMenu.setPermission(null);
            systemMenu.setComponentName("");
            systemMenu.setKeepAlive(false);
            systemMenu.setAffix(false);
            systemMenu.setLink(null);
            systemMenu.setIframeSrc(null);
            systemMenu.setAlwaysShow(true);
            return;
        }
        if (MenuTypeEnum.MENU.getType().equals(systemMenu.getType())) {
            systemMenu.setPermission(null);
            normalizeMenuRouteFields(systemMenu);
            return;
        }
        if (MenuTypeEnum.BUTTON.getType().equals(systemMenu.getType())) {
            systemMenu.setPath("");
            systemMenu.setComponent("");
            systemMenu.setComponentName("");
            systemMenu.setIcon("");
            systemMenu.setRedirect(null);
            systemMenu.setActivePath(null);
            systemMenu.setLink(null);
            systemMenu.setIframeSrc(null);
            systemMenu.setBadge(null);
            systemMenu.setBadgeType(null);
            systemMenu.setKeepAlive(false);
            systemMenu.setAffix(false);
            systemMenu.setHideBreadcrumb(false);
            systemMenu.setAlwaysShow(true);
        }
    }

    private void normalizeMenuRouteFields(SystemMenu systemMenu) {
        ThrowUtil.throwIf(StrUtil.isNotBlank(systemMenu.getLink()) && StrUtil.isNotBlank(systemMenu.getIframeSrc()), "外链地址与 iframe 地址不能同时设置！");
        if (StrUtil.isNotBlank(systemMenu.getIframeSrc())) {
            systemMenu.setComponent("IFrameView");
            return;
        }
        if (StrUtil.isNotBlank(systemMenu.getLink())) {
            systemMenu.setComponent("IFrameView");
        }
    }

    private void validateMenu(Long parentId, Long currentId, Integer type, String path, String permission,
                              String redirect, String activePath, String link, String iframeSrc) {
        validateMenuType(type);
        validateParentMenu(parentId, currentId, type);
        validateMenuPath(parentId, type, path);
        validatePermission(type, permission);
        validateMenuRouteReferences(redirect, activePath);
        validateLinkAndIframe(type, link, iframeSrc);
    }

    private void validateMenuRouteReferences(String redirect, String activePath) {
        ThrowUtil.throwIf(StrUtil.isNotBlank(redirect) && !UrlValidationUtils.isInternalRoutePath(redirect, true),
                "重定向路径必须是以 / 开头的站内路由！");
        ThrowUtil.throwIf(StrUtil.isNotBlank(activePath) && !UrlValidationUtils.isInternalRoutePath(activePath, true),
                "激活菜单路径必须是以 / 开头的站内路由！");
    }

    private void validateMenuType(Integer type) {
        boolean valid = MenuTypeEnum.DIR.getType().equals(type)
                || MenuTypeEnum.MENU.getType().equals(type)
                || MenuTypeEnum.BUTTON.getType().equals(type);
        ThrowUtil.throwIf(!valid, "菜单类型不合法！");
    }

    private void validateParentMenu(Long parentId, Long currentId, Integer type) {
        if (parentId == null || ID_ROOT.equals(parentId)) {
            ThrowUtil.throwIf(MenuTypeEnum.BUTTON.getType().equals(type), "按钮节点必须选择父级菜单！");
            return;
        }
        ThrowUtil.throwIf(Objects.equals(parentId, currentId), "父菜单不能选择自己！");
        SystemMenu systemMenu = getById(parentId);
        ThrowUtil.throwIfEmpty(systemMenu, "父菜单不存在！");
        ThrowUtil.throwIf(!MenuTypeEnum.DIR.getType().equals(systemMenu.getType())
                && !MenuTypeEnum.MENU.getType().equals(systemMenu.getType()), "父菜单必须是目录或菜单！");
        if (currentId != null) {
            validateParentNotChild(currentId, parentId);
        }
    }

    private void validateParentNotChild(Long currentId, Long parentId) {
        Long currentParentId = parentId;
        while (currentParentId != null && !ID_ROOT.equals(currentParentId)) {
            ThrowUtil.throwIf(Objects.equals(currentId, currentParentId), "父菜单不能选择当前节点或其子节点！");
            SystemMenu parent = getById(currentParentId);
            if (parent == null) {
                return;
            }
            currentParentId = parent.getParentId();
        }
    }

    private void validateMenuPath(Long parentId, Integer type, String path) {
        if (MenuTypeEnum.BUTTON.getType().equals(type)) {
            return;
        }
        boolean rootRoute = ID_ROOT.equals(parentId);
        ThrowUtil.throwIf(!UrlValidationUtils.isInternalRoutePath(path, rootRoute),
                rootRoute ? "顶级菜单路径必须是以 / 开头的站内路由！" : "子级菜单路径必须是相对站内路由！");
    }

    private void validatePermission(Integer type, String permission) {
        if (MenuTypeEnum.BUTTON.getType().equals(type)) {
            ThrowUtil.throwIf(StrUtil.isBlank(permission), "按钮权限标识不能为空！");
            return;
        }
        ThrowUtil.throwIf(StrUtil.isNotBlank(permission), "仅权限节点允许设置权限标识！");
    }

    private void validateLinkAndIframe(Integer type, String link, String iframeSrc) {
        boolean hasLink = StrUtil.isNotBlank(link);
        boolean hasIframe = StrUtil.isNotBlank(iframeSrc);
        ThrowUtil.throwIf(hasLink && hasIframe, "外链地址与 iframe 地址不能同时设置！");
        if (!hasLink && !hasIframe) {
            return;
        }
        ThrowUtil.throwIf(!MenuTypeEnum.MENU.getType().equals(type), "仅菜单节点支持外链地址或 iframe 地址！");
        ThrowUtil.throwIf(hasLink && !UrlValidationUtils.isInternalRouteOrHttpUrl(link),
                "外链地址必须是内部绝对路由或 HTTP(S) 地址！");
        ThrowUtil.throwIf(hasIframe && !UrlValidationUtils.isInternalRouteOrHttpUrl(iframeSrc),
                "iframe 地址必须是内部绝对路由或 HTTP(S) 地址！");
    }

    private void validateMenuName(String menuName, Long id) {
        if (StrUtil.isEmpty(menuName)) {
            return;
        }
        ThrowUtil.throwIf(exists(SYSTEM_MENU.NAME.eq(menuName).and(SYSTEM_MENU.ID.ne(id))), "已经存在该名字的菜单！");
    }

    private void validateComponentName(String componentName, Long id) {
        if (StrUtil.isEmpty(componentName)) {
            return;
        }
        ThrowUtil.throwIf(exists(SYSTEM_MENU.COMPONENT_NAME.eq(componentName).and(SYSTEM_MENU.ID.ne(id))), "已经存在该组件名的菜单！");
    }

    private List<SystemMenu> filterDisableMenus(List<SystemMenu> systemMenus) {
        if (CollUtil.isEmpty(systemMenus)) {
            return Collections.emptyList();
        }
        Map<Long, SystemMenu> menuMap = convertMap(systemMenus, SystemMenu::getId);
        List<SystemMenu> enabledMenus = new ArrayList<>();
        Set<Long> disabledMenuCache = new HashSet<>();
        for (SystemMenu systemMenu : systemMenus) {
            if (isMenuDisabled(systemMenu, menuMap, disabledMenuCache)) {
                continue;
            }
            enabledMenus.add(systemMenu);
        }
        return enabledMenus;
    }

    private boolean isMenuDisabled(SystemMenu node, Map<Long, SystemMenu> menuMap, Set<Long> disabledMenuCache) {
        if (disabledMenuCache.contains(node.getId())) {
            return true;
        }
        if (CommonStatusEnum.isDisable(node.getStatus())) {
            disabledMenuCache.add(node.getId());
            return true;
        }
        Long parentId = node.getParentId();
        if (ID_ROOT.equals(parentId)) {
            return false;
        }
        SystemMenu parent = menuMap.get(parentId);
        if (parent == null || isMenuDisabled(parent, menuMap, disabledMenuCache)) {
            disabledMenuCache.add(node.getId());
            return true;
        }
        return false;
    }

    List<GetSystemMenuTreeVO> buildMenuTree(List<SystemMenu> menuList) {
        if (CollUtil.isEmpty(menuList)) {
            return Collections.emptyList();
        }
        List<SystemMenu> routeMenus = new ArrayList<>(menuList);
        routeMenus.removeIf(menu -> MenuTypeEnum.BUTTON.getType().equals(menu.getType()));
        routeMenus.sort(Comparator.comparing(SystemMenu::getSort));
        Map<Long, GetSystemMenuTreeVO> treeNodeMap = new LinkedHashMap<>();
        routeMenus.forEach(menu -> treeNodeMap.put(menu.getId(), SystemMenuConvert.INSTANCE.toTreeVO(menu)));
        treeNodeMap.values().stream()
                .filter(node -> !Objects.equals(node.getParentId(), ID_ROOT))
                .forEach(childNode -> {
                    GetSystemMenuTreeVO parentNode = treeNodeMap.get(childNode.getParentId());
                    if (parentNode == null) {
                        log.error("[buildRouterTree][resource({}) 找不到父资源({})]", childNode.getId(), childNode.getParentId());
                        return;
                    }
                    if (parentNode.getChildren() == null) {
                        parentNode.setChildren(new ArrayList<>());
                    }
                    parentNode.getChildren().add(childNode);
                });
        return filterList(treeNodeMap.values(), node -> Objects.equals(node.getParentId(), ID_ROOT));
    }
}
