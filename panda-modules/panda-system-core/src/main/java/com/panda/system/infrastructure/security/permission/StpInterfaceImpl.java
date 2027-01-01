package com.panda.system.infrastructure.security.permission;

import cn.dev33.satoken.stp.StpInterface;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** 系统后台权限查询。未知认证域不获得任何默认权限。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StpInterfaceImpl implements StpInterface {
    private final SystemPermissionService systemPermissionService;
    private final SystemRoleService systemRoleService;
    private final SystemMenuRepository systemMenuRepository;
    private final SystemCacheService systemCacheService;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        if (!StpSystem.LOGIN_TYPE.equals(loginType)) {
            return List.of();
        }
        try {
            Long userId = Long.valueOf(loginId.toString());
            return systemCacheService.getOrLoad(SystemBusinessCacheTypes.USER_PERMISSION_CODES,
                    StpSystem.LOGIN_TYPE + ":" + userId, () -> {
                        Set<Long> roleIds = getEnabledRoles(userId).stream()
                                .map(SystemRoleVO::getId).collect(Collectors.toSet());
                        if (roleIds.isEmpty()) {
                            return List.of();
                        }
                        Set<Long> menuIds = systemPermissionService.queryRoleMenusByRoleIds(roleIds);
                        if (menuIds.isEmpty()) {
                            return List.of();
                        }
                        return systemMenuRepository.findByIds(menuIds).stream()
                                .filter(menu -> MenuTypeEnum.BUTTON.getType().equals(menu.getType()))
                                .filter(menu -> CommonStatusEnum.isEnable(menu.getStatus()))
                                .map(SystemMenu::getPermission)
                                .filter(code -> code != null && !code.isBlank())
                                .distinct().toList();
                    }, CacheConstant.CACHE_TTL_MEDIUM);
        } catch (Exception e) {
            log.error("获取系统账号权限失败, loginId={}", loginId, e);
            return List.of();
        }
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        if (!StpSystem.LOGIN_TYPE.equals(loginType)) {
            return List.of();
        }
        try {
            return getEnabledRoles(Long.valueOf(loginId.toString())).stream()
                    .map(SystemRoleVO::getCode)
                    .filter(code -> code != null && !code.isBlank()).distinct().toList();
        } catch (Exception e) {
            log.error("获取系统账号角色失败, loginId={}", loginId, e);
            return List.of();
        }
    }

    private List<SystemRoleVO> getEnabledRoles(Long userId) {
        return systemRoleService.getSystemRolesByUserId(userId).stream()
                .filter(role -> CommonStatusEnum.isEnable(role.getStatus())).toList();
    }
}
