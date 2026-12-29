package com.panda.config.security;

import com.panda.config.security.SaTokenConfigure;
import cn.dev33.satoken.config.SaTokenConfig;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.model.SaRequest;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.context.model.SaStorage;
import cn.dev33.satoken.exception.BackResultException;
import cn.dev33.satoken.strategy.SaStrategy;
import com.panda.security.auth.StpSystem;
import com.panda.security.auth.SystemSessionManager;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.verifyNoInteractions;

class SaTokenConfigureTest {

    @Test
    void businessAndDocumentationWhitelistsRemainExact() {
        assertArrayEquals(new String[]{
                "/system/auth/login", "/system/auth/refresh", "/ws/monitor", "/ws/notification"
        }, (String[]) ReflectionTestUtils.getField(SaTokenConfigure.class, "BUSINESS_EXCLUDE_PATTERNS"));
        assertArrayEquals(new String[]{
                "/v3/**", "/webjars/**", "/swagger-ui/**", "/swagger-resources/**",
                "/favicon.ico", "/api", "/api-docs", "/api-docs/**", "/swagger-ui.html"
        }, (String[]) ReflectionTestUtils.getField(SaTokenConfigure.class, "SWAGGER_EXCLUDE_PATTERNS"));
    }

    @Test
    void statefulLogicUsesOnlyTheSystemLoginDomain() {
        SaTokenConfigure configure = new SaTokenConfigure();
        ReflectionTestUtils.setField(configure, "saTokenConfig", new SaTokenConfig());

        StpLogic logic = configure.stpLogicSystem();

        assertEquals(StpSystem.LOGIN_TYPE, logic.getLoginType());
    }

    @Test
    void protectedSystemRequestsRequireSaTokenLoginBeforeActiveSessionValidation() {
        SystemSessionManager manager = mock(SystemSessionManager.class);
        SaTokenConfigure configure = withSessionManager(manager);
        List<String> checks = new ArrayList<>();
        when(manager.requireActive("access-token")).thenAnswer(invocation -> {
            checks.add("session");
            return new SystemSessionManager.SessionIdentity("42.session", 42L, 3L);
        });

        try (var system = mockStatic(StpSystem.class)) {
            system.when(StpSystem::checkLogin).thenAnswer(invocation -> {
                checks.add("login");
                return null;
            });
            system.when(StpSystem::getTokenValue).thenReturn("access-token");

            withRoute("/system/users", () -> configure.checkAuthorizedRequest(null));

            assertEquals(List.of("login", "session"), checks);
            system.verify(StpSystem::checkLogin);
            system.verify(StpSystem::getTokenValue);
            system.verifyNoMoreInteractions();
        }
        verify(manager).requireActive("access-token");
        verifyNoMoreInteractions(manager);
    }

    @Test
    void missingSaTokenLoginNeverReachesTheSessionAuthority() {
        SystemSessionManager manager = mock(SystemSessionManager.class);
        SaTokenConfigure configure = withSessionManager(manager);
        SecurityException denied = new SecurityException("Not logged in");

        try (var system = mockStatic(StpSystem.class)) {
            system.when(StpSystem::checkLogin).thenThrow(denied);
            withRoute("/system/users", () -> assertSame(denied, assertThrows(
                    SecurityException.class, () -> configure.checkAuthorizedRequest(null))));
            system.verify(StpSystem::checkLogin);
            system.verifyNoMoreInteractions();
        }
        verifyNoInteractions(manager);
    }

    @Test
    void inactiveOrUnavailableSessionAuthorityFailsClosedAfterSaTokenLogin() {
        for (RuntimeException denied : List.of(
                new SecurityException("Session revoked"), new IllegalStateException("Session store unavailable"))) {
            SystemSessionManager manager = mock(SystemSessionManager.class);
            SaTokenConfigure configure = withSessionManager(manager);
            when(manager.requireActive("access-token")).thenThrow(denied);

            try (var system = mockStatic(StpSystem.class)) {
                system.when(StpSystem::getTokenValue).thenReturn("access-token");
                withRoute("/system/auth/logout", () -> assertSame(denied, assertThrows(
                        denied.getClass(), () -> configure.checkAuthorizedRequest(null))));
                system.verify(StpSystem::checkLogin);
            }
            verify(manager).requireActive("access-token");
            verifyNoMoreInteractions(manager);
        }
    }

    @Test
    void onlyExplicitLoginRefreshWebsocketAndDocumentationRoutesSkipTheGuard() {
        SystemSessionManager manager = mock(SystemSessionManager.class);
        SaTokenConfigure configure = withSessionManager(manager);

        try (var system = mockStatic(StpSystem.class)) {
            for (String route : List.of("/system/auth/login", "/system/auth/refresh", "/ws/monitor",
                    "/ws/notification", "/v3/api-docs", "/swagger-ui/index.html")) {
                withRoute(route, () -> configure.checkAuthorizedRequest(null));
            }
            system.verifyNoInteractions();
        }
        verifyNoInteractions(manager);
    }

    @Test
    void logoutAndRegistrationDoNotInheritTheLoginExclusion() {
        SystemSessionManager manager = mock(SystemSessionManager.class);
        SaTokenConfigure configure = withSessionManager(manager);
        when(manager.requireActive("access-token"))
                .thenReturn(new SystemSessionManager.SessionIdentity("42.session", 42L, 3L));

        try (var system = mockStatic(StpSystem.class)) {
            system.when(StpSystem::getTokenValue).thenReturn("access-token");
            withRoute("/system/auth/logout", () -> configure.checkAuthorizedRequest(null));
            withRoute("/system/auth/register", () -> configure.checkAuthorizedRequest(null));
            system.verify(StpSystem::checkLogin, org.mockito.Mockito.times(2));
        }
        verify(manager, org.mockito.Mockito.times(2)).requireActive("access-token");
    }

    @Test
    void legacyAndUnknownBusinessRoutesAreDeniedWithoutConsultingLoginState() {
        SystemSessionManager manager = mock(SystemSessionManager.class);
        SaTokenConfigure configure = withSessionManager(manager);

        try (var system = mockStatic(StpSystem.class)) {
            for (String route : List.of("/admin", "/admin/auth/login", "/admin/auth/refresh", "/admin/system/users",
                    "/user", "/user/auth/login", "/user/notification/list", "/base/internal", "/ws/other")) {
                withRoute(route, () -> {
                    NotPermissionException denied = assertThrows(NotPermissionException.class,
                            () -> configure.checkAuthorizedRequest(null), route);
                    assertEquals(StpSystem.LOGIN_TYPE, denied.getLoginType());
                });
            }
            system.verifyNoInteractions();
        }
        verifyNoInteractions(manager);
    }

    @Test
    void corsHeadersStayBoundToTheBearerRequestContract() {
        assertEquals("Authorization, Content-Type, Accept-Language", ReflectionTestUtils.getField(
                SaTokenConfigure.class, "CORS_ALLOWED_HEADERS"));
    }

    @Test
    void trustedCorsOriginReceivesOnlyTheDeclaredRequestHeaders() {
        SaTokenConfigure configure = configuredWith("https://admin.example.com");
        SaRequest request = mock(SaRequest.class);
        SaResponse response = mock(SaResponse.class);
        SaStorage storage = mock(SaStorage.class);
        when(request.getHeader("Origin")).thenReturn("https://admin.example.com");
        when(request.getMethod()).thenReturn("GET");
        when(response.setHeader(anyString(), anyString())).thenReturn(response);

        try (var saHolder = mockStatic(SaHolder.class)) {
            saHolder.when(SaHolder::getRequest).thenReturn(request);
            configure.corsHandle().execute(request, response, storage);
        }

        verify(response).setHeader("Vary", "Origin");
        verify(response).setHeader("Access-Control-Allow-Origin", "https://admin.example.com");
        verify(response).setHeader("Access-Control-Allow-Credentials", "true");
        verify(response).setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        verify(response).setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type, Accept-Language");
        verify(response).setHeader("Access-Control-Max-Age", "3600");
    }

    @Test
    void untrustedCorsOriginReceivesNoAuthorizationHeaders() {
        SaTokenConfigure configure = configuredWith("https://admin.example.com");
        SaRequest request = mock(SaRequest.class);
        SaResponse response = mock(SaResponse.class);
        SaStorage storage = mock(SaStorage.class);
        when(request.getHeader("Origin")).thenReturn("https://evil.example.com");
        when(request.getMethod()).thenReturn("GET");
        when(response.setHeader("Vary", "Origin")).thenReturn(response);

        try (var saHolder = mockStatic(SaHolder.class)) {
            saHolder.when(SaHolder::getRequest).thenReturn(request);
            configure.corsHandle().execute(request, response, storage);
        }

        verify(response).setHeader("Vary", "Origin");
        verifyNoMoreInteractions(response);
    }

    @Test
    void optionsPreflightExitsBeforeRouteAuthentication() {
        SaTokenConfigure configure = configuredWith("https://admin.example.com");
        SaRequest request = mock(SaRequest.class);
        SaResponse response = mock(SaResponse.class);
        SaStorage storage = mock(SaStorage.class);
        when(request.getMethod()).thenReturn("OPTIONS");

        try (var saHolder = mockStatic(SaHolder.class)) {
            saHolder.when(SaHolder::getRequest).thenReturn(request);
            assertThrows(BackResultException.class, () -> configure.corsHandle().execute(request, response, storage));
        }
    }

    @Test
    void blankConfigurationDoesNotAllowCrossOriginRequests() {
        SaTokenConfigure configure = configuredWith(" ");

        assertNull(configure.resolveCorsOrigin("https://example.com"));
        assertNull(configure.resolveCorsOrigin(null));
    }

    @Test
    void localAdminOriginIsAllowedWithoutPermittingOtherOrigins() {
        SaTokenConfigure configure = configuredWith("http://localhost:5999");

        assertEquals("http://localhost:5999", configure.resolveCorsOrigin("http://localhost:5999"));
        assertNull(configure.resolveCorsOrigin("http://localhost:5173"));
    }

    @Test
    void wildcardConfigurationDoesNotReflectArbitraryOriginsForCredentialedRequests() {
        SaTokenConfigure configure = configuredWith("*");

        assertNull(configure.resolveCorsOrigin("https://example.com"));
        assertNull(configure.resolveCorsOrigin(null));
    }

    @Test
    void explicitOriginListAllowsOnlyExactConfiguredOrigins() {
        SaTokenConfigure configure = configuredWith("https://admin.example.com, https://app.example.com");

        assertEquals("https://app.example.com", configure.resolveCorsOrigin("https://app.example.com"));
        assertNull(configure.resolveCorsOrigin("https://evil.example.com"));
    }

    private static SaTokenConfigure withSessionManager(SystemSessionManager manager) {
        SaTokenConfigure configure = new SaTokenConfigure();
        ReflectionTestUtils.setField(configure, "sessionManager", manager);
        return configure;
    }

    private static void withRoute(String route, Runnable assertion) {
        SaRequest request = mock(SaRequest.class);
        when(request.getRequestPath()).thenReturn(route);
        var originalRouteMatcher = SaStrategy.instance.routeMatcher;
        SaStrategy.instance.routeMatcher = (pattern, path) -> {
            if ("/**".equals(pattern) || pattern.equals(path)) {
                return true;
            }
            if (!pattern.endsWith("/**")) {
                return false;
            }
            String root = pattern.substring(0, pattern.length() - 3);
            return path.equals(root) || path.startsWith(root + "/");
        };
        try (var holder = mockStatic(SaHolder.class)) {
            holder.when(SaHolder::getRequest).thenReturn(request);
            assertion.run();
        } finally {
            SaStrategy.instance.routeMatcher = originalRouteMatcher;
        }
    }

    private static SaTokenConfigure configuredWith(String allowedOrigins) {
        SaTokenConfigure configure = new SaTokenConfigure();
        ReflectionTestUtils.setField(configure, "allowedOrigins", allowedOrigins);
        return configure;
    }
}
