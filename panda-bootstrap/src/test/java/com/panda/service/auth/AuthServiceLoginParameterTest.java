package com.panda.service.auth;

import com.panda.system.application.service.auth.SystemAuthServiceImpl;
import com.panda.security.auth.AuthenticationRevocationCoordinator;
import com.panda.system.application.service.auth.LoginFailGuard;
import com.panda.system.application.service.SystemUsersService;
import com.panda.system.application.service.SystemRoleService;
import com.panda.system.application.service.SystemMenuService;
import com.panda.system.application.service.SystemCacheInvalidationService;
import cn.dev33.satoken.exception.NotLoginException;
import com.panda.api.log.LogPage;
import com.panda.api.log.LoginLogQueryApi;
import com.panda.api.log.LoginLogRecorder;
import com.panda.common.constant.CacheConstant;
import com.panda.common.entity.PageParam;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.dto.auth.SystemLoginRequest;
import com.panda.system.domain.dto.auth.UpdatePasswordRequest;
import com.panda.system.domain.dto.auth.UpdateProfileRequest;
import com.panda.system.domain.dto.user.UpdateSystemUserDTO;
import com.panda.system.domain.entity.SystemUsers;
import com.panda.system.domain.repository.SystemUsersRepository;
import com.panda.framework.web.ClientIpResolver;
import com.panda.framework.web.WebSecurityProperties;
import com.panda.security.auth.StpSystem;
import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionManager.TerminalMetadata;
import com.panda.common.util.PasswordUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;
import java.util.function.LongPredicate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** System-only service integration; storage and concurrency contracts have real-Redis tests. */
@ExtendWith(MockitoExtension.class)
class AuthServiceLoginParameterTest {
    @Mock SystemUsersService users;
    @Mock SystemUsersRepository usersRepository;
    @Mock SystemCacheInvalidationService cache;
    @Mock SystemRoleService roles;
    @Mock SystemMenuService menus;
    @Mock LoginLogRecorder logs;
    @Mock LoginLogQueryApi history;
    @Mock LoginFailGuard failures;
    @Mock SystemSessionManager sessions;
    @Mock AuthenticationRevocationCoordinator revocations;

    private SystemAuthServiceImpl service() {
        StaticListableBeanFactory factory = new StaticListableBeanFactory();
        factory.addBean("history", history);
        return new SystemAuthServiceImpl(users, usersRepository, cache, roles, menus, logs,
                factory.getBeanProvider(LoginLogQueryApi.class), failures,
                new ClientIpResolver(new WebSecurityProperties()), sessions, revocations);
    }

    @Test
    void authenticationRejectionHasStableMessageAndNoCredentialsIssued() {
        when(usersRepository.findByUsername(anyString())).thenReturn(null);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.10");
        BusinessException error = assertThrows(BusinessException.class,
                () -> service().login(new SystemLoginRequest("missing", "incorrect", null), request));
        assertEquals("用户名或密码错误", error.getMessage());
        verify(failures).increment(CacheConstant.SYSTEM_LOGIN_FAIL_COUNT, "missing", "203.0.113.10");
        verify(logs).recordLoginFailure("missing", "用户名或密码错误", "203.0.113.10", null);
        verifyNoInteractions(sessions);
    }

    @Test
    void infrastructureFailureIsNotCountedAsBadPassword() {
        when(usersRepository.findByUsername(anyString())).thenThrow(new IllegalStateException("database unavailable"));
        assertThrows(IllegalStateException.class,
                () -> service().login(new SystemLoginRequest("system_user", "password", null), new MockHttpServletRequest()));
        verify(failures, never()).increment(anyString(), anyString(), anyString());
        verifyNoInteractions(logs, sessions);
    }

    @Test
    void loginBindsServerTerminalMetadata() {
        SystemUsers user = SystemUsers.builder().id(7L).username("system_user").realName("System User")
                .password(PasswordUtils.encode("password")).status(0).build();
        when(usersRepository.findByUsername(anyString())).thenReturn(user);
        when(roles.hasEnabledRole(7L)).thenReturn(true);
        when(sessions.issue(eq(7L), any())).thenReturn(tokens());
        MockHttpServletRequest http = new MockHttpServletRequest();
        http.setRemoteAddr("203.0.113.10"); http.addHeader("User-Agent", "test-agent");
        assertEquals("access", service().login(new SystemLoginRequest("system_user", "password", "device"), http).getAccessToken());
        ArgumentCaptor<TerminalMetadata> metadata = ArgumentCaptor.forClass(TerminalMetadata.class);
        verify(sessions).issue(eq(7L), metadata.capture());
        assertEquals(new TerminalMetadata("device", "system_user", "System User", "203.0.113.10", "test-agent"), metadata.getValue());
    }

    @Test
    void refreshReturnsNewAccessWithTheSameLongCredential() {
        when(usersRepository.findById(7L)).thenReturn(SystemUsers.builder().id(7L).status(0).build());
        when(roles.hasEnabledRole(7L)).thenReturn(true);
        when(sessions.refresh(eq("long-token"), eq("device"), any())).thenAnswer(invocation -> {
            LongPredicate allowed = invocation.getArgument(2);
            assertTrue(allowed.test(7L));
            return tokens();
        });
        var response = service().refresh("long-token", "device", new MockHttpServletRequest());
        assertEquals("access", response.getAccessToken());
        assertEquals("long-token", response.getRefreshToken());
    }

    @Test
    void disabledAccountCannotRefresh() {
        when(usersRepository.findById(7L)).thenReturn(SystemUsers.builder().id(7L).status(1).build());
        when(sessions.refresh(eq("long-token"), eq("device"), any())).thenAnswer(invocation -> {
            LongPredicate allowed = invocation.getArgument(2);
            if (!allowed.test(7L)) {
                throw new NotLoginException("expired", StpSystem.LOGIN_TYPE, NotLoginException.INVALID_TOKEN);
            }
            return tokens();
        });

        assertThrows(NotLoginException.class,
                () -> service().refresh("long-token", "device", new MockHttpServletRequest()));
        verifyNoInteractions(roles);
    }

    @Test
    void logoutNeverCleansUpBeforeAuthoritativeRevokeAndDoesNotSwallowFailure() {
        doThrow(new IllegalStateException("Redis unavailable")).when(revocations).logout("access");
        try (MockedStatic<StpSystem> stp = mockStatic(StpSystem.class)) {
            stp.when(StpSystem::getTokenValue).thenReturn("access");
            assertThrows(IllegalStateException.class, () -> service().logout());
            stp.verify(StpSystem::logout, never());
        }
    }


    @Test
    void updatePasswordSchedulesRevocationOnlyAfterPersistingThePassword() {
        when(usersRepository.findById(7L)).thenReturn(SystemUsers.builder().id(7L).password(PasswordUtils.encode("old-password")).build());
        when(usersRepository.update(any(SystemUsers.class))).thenReturn(true);
        try (MockedStatic<StpSystem> stp = mockStatic(StpSystem.class)) {
            stp.when(StpSystem::getLoginIdAsLong).thenReturn(7L);
            service().updatePassword(passwordRequest());
        }
        var order = inOrder(usersRepository, revocations);
        order.verify(usersRepository).update(any(SystemUsers.class));
        order.verify(revocations).revokeAccountAfterCommit(7L);
    }

    @Test
    void failedPasswordPersistenceDoesNotKickout() {
        when(usersRepository.findById(7L)).thenReturn(SystemUsers.builder().id(7L).password(PasswordUtils.encode("old-password")).build());
        when(usersRepository.update(any(SystemUsers.class))).thenReturn(false);
        try (MockedStatic<StpSystem> stp = mockStatic(StpSystem.class)) {
            stp.when(StpSystem::getLoginIdAsLong).thenReturn(7L);
            assertThrows(BusinessException.class, () -> service().updatePassword(passwordRequest()));
        }
        verifyNoInteractions(revocations);
    }

    @Test
    void profileUsesSelfProfilePathAndPreservesAllFields() {
        when(usersRepository.findById(7L)).thenReturn(SystemUsers.builder().id(7L).build());
        when(users.updateSelfProfile(any())).thenReturn(true);
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setRealName("Name"); request.setEmail("name@example.test"); request.setMobile("13800138000");
        request.setAvatar("avatar"); request.setSex(1); request.setContactAddress("Address"); request.setIntroduction("Introduction");
        try (MockedStatic<StpSystem> stp = mockStatic(StpSystem.class)) {
            stp.when(StpSystem::getLoginIdAsLong).thenReturn(7L);
            service().updateProfile(request);
        }
        ArgumentCaptor<UpdateSystemUserDTO> update = ArgumentCaptor.forClass(UpdateSystemUserDTO.class);
        verify(users).updateSelfProfile(update.capture());
        assertEquals(7L, update.getValue().getId());
        assertEquals(request.getRealName(), update.getValue().getRealName());
        assertEquals(request.getEmail(), update.getValue().getEmail());
        assertEquals(request.getMobile(), update.getValue().getMobile());
        assertEquals(request.getAvatar(), update.getValue().getAvatar());
        assertEquals(request.getSex(), update.getValue().getSex());
        assertEquals(request.getContactAddress(), update.getValue().getContactAddress());
        assertEquals(request.getIntroduction(), update.getValue().getIntroduction());
        verify(users, never()).updateUser(any());
    }

    @Test
    void failedProfilePersistenceIsRejected() {
        when(usersRepository.findById(7L)).thenReturn(SystemUsers.builder().id(7L).build());
        when(users.updateSelfProfile(any())).thenReturn(false);
        try (MockedStatic<StpSystem> stp = mockStatic(StpSystem.class)) {
            stp.when(StpSystem::getLoginIdAsLong).thenReturn(7L);
            assertThrows(BusinessException.class, () -> service().updateProfile(new UpdateProfileRequest()));
        }
    }

    @Test
    void ownHistoryAlwaysUsesCurrentSystemIdentity() {
        when(history.findByUser(7L, 2, 20)).thenReturn(new LogPage<>(List.of(), 0));
        try (MockedStatic<StpSystem> stp = mockStatic(StpSystem.class)) {
            stp.when(StpSystem::getLoginIdAsLong).thenReturn(7L);
            assertEquals(0L, service().getMyLoginLogs(PageParam.builder().pageNo(2).pageSize(20).build()).getTotal());
        }
        verify(history).findByUser(7L, 2, 20);
    }

    private static SystemSessionManager.IssuedTokens tokens() {
        return new SystemSessionManager.IssuedTokens("access", 7200, "long-token");
    }
    private static UpdatePasswordRequest passwordRequest() {
        UpdatePasswordRequest request = new UpdatePasswordRequest();
        request.setOldPassword("old-password"); request.setNewPassword("new-password"); request.setConfirmPassword("new-password");
        return request;
    }
}
