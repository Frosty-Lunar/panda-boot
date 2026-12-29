package com.panda.system.application.service.auth;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.panda.common.constant.CacheConstant;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.entity.PageParam;
import com.panda.common.entity.PageResult;
import com.panda.system.domain.dto.auth.SystemLoginRequest;
import com.panda.system.domain.dto.auth.UpdatePasswordRequest;
import com.panda.system.domain.dto.auth.UpdateProfileRequest;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.dto.user.UpdateSystemUserDTO;
import com.panda.system.domain.vo.auth.SystemLoginResponse;
import com.panda.system.domain.vo.auth.SystemUserInfoResponse;
import com.panda.api.log.LoginLogVO;
import com.panda.system.domain.vo.menu.GetSystemMenuTreeVO;
import com.panda.system.domain.vo.role.SystemRoleVO;
import com.panda.security.auth.StpSystem;
import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionStore.TerminalMetadata;
import com.panda.system.application.service.SystemAccountSecurityService;
import com.panda.api.log.LoginLogRecorder;
import com.panda.api.log.LoginLogQueryApi;
import com.panda.common.exception.BusinessException;
import org.springframework.beans.factory.ObjectProvider;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemMenuService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.SystemUsersService;
import com.panda.framework.web.ClientIpResolver;
import com.panda.common.util.PasswordUtils;
import com.panda.common.util.ThrowUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.panda.system.domain.entity.table.SystemUsersTableDef.SYSTEM_USERS;
import static com.panda.common.util.CollectionUtils.convertSet;

/**
 * 管理端认证服务实现
 * <p>
 * 登录成功/退出/踢下线/顶下线的日志由 SaTokenEventListener 统一监听记录。
 * 登录失败日志因不触发 Sa-Token 事件，仍在 catch 块中手动调用记录。
 *
 * @author Panda
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemAuthServiceImpl implements SystemAuthService {

    private static final String LOGIN_FAILURE_MESSAGE = "用户名或密码错误";
    private static final String REFRESH_EXPIRED_MESSAGE = "登录状态已过期，请重新登录";

    private final SystemUsersService systemUsersService;
    private final SystemCacheInvalidationService systemCacheInvalidationService;
    private final SystemRoleService systemRoleService;
    private final SystemMenuService systemMenuService;
    private final LoginLogRecorder loginLogRecorder;
    private final ObjectProvider<LoginLogQueryApi> loginLogQueryProvider;
    private final LoginFailGuard loginFailGuard;
    private final ClientIpResolver clientIpResolver;
    private final RefreshTokenService refreshTokenService;
    private final SystemAccountSecurityService accountSecurityService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SystemLoginResponse login(SystemLoginRequest request, HttpServletRequest httpRequest) {
        String clientIp = clientIpResolver.resolve(httpRequest);
        String userAgent = httpRequest.getHeader("User-Agent");
        loginFailGuard.checkLimit(CacheConstant.SYSTEM_LOGIN_FAIL_COUNT, request.getUsername(), clientIp);
        try {
            SystemLoginResponse response = doLogin(request, clientIp, userAgent, request.getDeviceId());
            loginFailGuard.clear(CacheConstant.SYSTEM_LOGIN_FAIL_COUNT, request.getUsername(), clientIp);
            return response;
        } catch (com.panda.common.exception.BusinessException e) {
            loginFailGuard.increment(CacheConstant.SYSTEM_LOGIN_FAIL_COUNT, request.getUsername(), clientIp);
            loginLogRecorder.recordLoginFailure(
                    request.getUsername(), LOGIN_FAILURE_MESSAGE, clientIp, userAgent);
            throw e;
        }
    }

    @Override
    public SystemUserInfoResponse getLoginUserInfo() {
        Long userId = StpSystem.getLoginIdAsLong();
        SystemUsers user = systemUsersService.getById(userId);
        ThrowUtil.throwIfEmpty(user, "用户不存在");

        List<SystemRoleVO> roles = getEnabledSystemRoles(userId);
        Set<String> roleCodes = convertSet(roles, SystemRoleVO::getCode);
        List<String> permissions = StpSystem.getStpLogic().getPermissionList();
        String homePath = resolveHomePath();

        return new SystemUserInfoResponse(
                user.getId(), user.getUsername(), user.getRealName(),
                user.getAvatar(), user.getEmail(), user.getMobile(),
                user.getSex(), user.getContactAddress(), user.getIntroduction(),
                roleCodes, permissions, homePath
        );
    }

    @Override
    public List<String> getPermissionCodes() {
        return StpSystem.getStpLogic().getPermissionList();
    }

    @Override
    public PageResult<LoginLogVO> getMyLoginLogs(PageParam pageParam) {
        LoginLogQueryApi query = loginLogQueryProvider.getIfAvailable();
        if (query == null) { throw new BusinessException("日志查询功能未启用"); }
        var page = query.findByUser(StpSystem.getLoginIdAsLong(),
                pageParam.getPageNo(), pageParam.getPageSize());
        return new PageResult<>(page.records(), page.total());
    }

    @Override
    public void logout() {
        String accessToken = StpSystem.getTokenValue();
        // Authoritative SID must be terminal before Sa-Token cleanup; failures must propagate.
        refreshTokenService.revokeAccessSession(accessToken);
        StpSystem.logout();
    }

    @Override
    public SystemLoginResponse refresh(String refreshToken, String deviceId, HttpServletRequest httpRequest) {
        SystemSessionManager.IssuedTokens issued = refreshTokenService.rotate(refreshToken, deviceId);
        SystemUsers user = systemUsersService.getById(issued.userId());
        ThrowUtil.throwIfEmpty(user, REFRESH_EXPIRED_MESSAGE);
        return response(issued);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProfile(UpdateProfileRequest request) {
        Long userId = StpSystem.getLoginIdAsLong();
        SystemUsers user = systemUsersService.getById(userId);
        ThrowUtil.throwIfEmpty(user, "用户不存在");

        ThrowUtil.throwIf(!Boolean.TRUE.equals(systemUsersService.updateSelfProfile(UpdateSystemUserDTO.builder()
                .id(userId)
                .realName(request.getRealName())
                .email(request.getEmail())
                .mobile(request.getMobile())
                .avatar(request.getAvatar())
                .sex(request.getSex())
                .contactAddress(request.getContactAddress())
                .introduction(request.getIntroduction())
                .build())), "个人信息修改失败，请稍后重试");

        log.info("管理员更新个人信息成功: userId={}", userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePassword(UpdatePasswordRequest request) {
        ThrowUtil.throwIf(!request.getNewPassword().equals(request.getConfirmPassword()), "两次输入的密码不一致");

        Long userId = StpSystem.getLoginIdAsLong();
        SystemUsers user = systemUsersService.getById(userId);
        ThrowUtil.throwIfEmpty(user, "用户不存在");

        ThrowUtil.throwIf(!PasswordUtils.matches(request.getOldPassword(), user.getPassword()), "旧密码错误");

        SystemUsers updateUser = SystemUsers.builder()
                .id(userId)
                .password(PasswordUtils.encode(request.getNewPassword()))
                .build();
        ThrowUtil.throwIf(!Boolean.TRUE.equals(systemUsersService.updateById(updateUser)), "密码修改失败，请稍后重试");
        accountSecurityService.advanceVersion(userId);
        afterCommit(() -> kickoutUser(userId));

        log.info("管理员修改密码成功并踢出所有登录会话: userId={}", userId);
    }

    // ==================== 私有方法 ====================

    private void afterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
            return;
        }
        task.run();
    }

    private void kickoutUser(Long userId) {
        // The password transaction already advanced authVersion; every SID guard validates it.
        StpSystem.getStpLogic().kickout(userId);
    }

    private SystemLoginResponse doLogin(SystemLoginRequest request, String clientIp, String userAgent, String deviceId) {
        SystemUsers user = systemUsersService.getOne(SYSTEM_USERS.USERNAME.eq(request.getUsername()));
        ThrowUtil.throwIfEmpty(user, LOGIN_FAILURE_MESSAGE);

        ThrowUtil.throwIf(
                CommonStatusEnum.DISABLE.getStatus().equals(user.getStatus()),
                LOGIN_FAILURE_MESSAGE
        );

        ThrowUtil.throwIf(!PasswordUtils.matches(request.getPassword(), user.getPassword()), LOGIN_FAILURE_MESSAGE);
        ThrowUtil.throwIf(!systemRoleService.hasEnabledRole(user.getId()),
                LOGIN_FAILURE_MESSAGE);

        SystemUsers updateUser = SystemUsers.builder()
                .id(user.getId())
                .loginTime(LocalDateTime.now())
                .loginIp(clientIp)
                .build();
        if (Boolean.TRUE.equals(systemUsersService.updateById(updateUser))) {
            systemCacheInvalidationService.invalidateUserInfo(user.getId());
        }

        SystemLoginResponse response = createAccessToken(user, clientIp, userAgent, deviceId);

        log.info("管理员登录成功: userId={}, username={}", user.getId(), user.getUsername());

        return response;
    }

    private SystemLoginResponse createAccessToken(SystemUsers user, String clientIp, String userAgent, String deviceId) {
        Long version = user.getAuthVersion();
        ThrowUtil.throwIf(version == null || version < 0, REFRESH_EXPIRED_MESSAGE);
        return response(refreshTokenService.issue(user.getId(), version,
                new TerminalMetadata(deviceId, user.getUsername(), user.getRealName(), clientIp, userAgent)));
    }

    private SystemLoginResponse response(SystemSessionManager.IssuedTokens issued) {
        return new SystemLoginResponse(issued.accessToken(), issued.expiresTime(), issued.refreshToken());
    }

    /**
     * 首页 path 完全由当前登录用户菜单树（库表 system_menu）推导，
     * 禁止写死 /dashboard（框架默认，库中通常不存在）。
     */
    private String resolveHomePath() {
        List<GetSystemMenuTreeVO> menuTree = systemMenuService.getSystemMenuTree();
        // 优先固定标签页（affix），否则第一个可落地叶子
        String homePath = findFirstMenuPath(menuTree, "", true);
        if (StrUtil.isBlank(homePath)) {
            homePath = findFirstMenuPath(menuTree, "", false);
        }
        // 仅菜单为空时的兜底；正常环境应来自库配置
        return StrUtil.blankToDefault(homePath, "/analytics");
    }

    /**
     * 取可落地页面 path：有真实页面组件 / 外链 / iframe 的叶子。
     * 目录、BasicLayout 不能作为 home，否则前端全局 404。
     *
     * @param affixOnly true 时只返回 affix=true 的叶子
     */
    private String findFirstMenuPath(List<GetSystemMenuTreeVO> menus, String parentPath, boolean affixOnly) {
        if (CollUtil.isEmpty(menus)) {
            return null;
        }
        for (GetSystemMenuTreeVO menu : menus) {
            if (menu == null) {
                continue;
            }
            String currentPath = joinMenuPath(parentPath, menu.getPath());
            List<GetSystemMenuTreeVO> children = menu.getChildren();
            if (CollUtil.isNotEmpty(children)) {
                String childPath = findFirstMenuPath(children, currentPath, affixOnly);
                if (StrUtil.isNotBlank(childPath)) {
                    return childPath;
                }
            }
            if (affixOnly && !Boolean.TRUE.equals(menu.getAffix())) {
                continue;
            }
            if (isLandingPage(menu) && StrUtil.isNotBlank(currentPath)) {
                return currentPath;
            }
        }
        return null;
    }

    /** 可直接打开的页面（非目录壳） */
    private boolean isLandingPage(GetSystemMenuTreeVO menu) {
        if (StrUtil.isNotBlank(menu.getLink()) || StrUtil.isNotBlank(menu.getIframeSrc())) {
            return true;
        }
        String component = menu.getComponent();
        if (StrUtil.isBlank(component)) {
            return false;
        }
        // 目录常用占位，不能当首页
        return !"BasicLayout".equalsIgnoreCase(component)
                && !"LAYOUT".equalsIgnoreCase(component);
    }

    private String joinMenuPath(String parentPath, String path) {
        if (StrUtil.isBlank(path)) {
            return parentPath;
        }
        if (path.startsWith("/")) {
            return path;
        }
        if (StrUtil.isBlank(parentPath) || "/".equals(parentPath)) {
            return "/" + path;
        }
        return StrUtil.removeSuffix(parentPath, "/") + "/" + path;
    }

    private List<SystemRoleVO> getEnabledSystemRoles(Long userId) {
        return systemRoleService.getSystemRolesByUserId(userId).stream()
                .filter(role -> CommonStatusEnum.isEnable(role.getStatus()))
                .collect(Collectors.toList());
    }

}
