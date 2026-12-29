package com.panda.controller.monitor;

import com.panda.system.interfaces.web.monitor.SystemOnlineUserController;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.panda.system.domain.dto.monitor.onlineuser.OnlineUserQueryDTO;
import com.panda.system.domain.dto.monitor.onlineuser.RevokeAccountSessionsDTO;
import com.panda.system.domain.dto.monitor.onlineuser.RevokeSessionDTO;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.monitor.SystemOnlineUserService;
import jakarta.validation.Valid;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class SystemOnlineUserControllerTest {

    @Test
    void exposesOnlyCanonicalSessionReadAndRevokeEndpoints() throws Exception {
        assertArrayEquals(new String[]{"/page"}, SystemOnlineUserController.class
                .getDeclaredMethod("pageQuery", OnlineUserQueryDTO.class).getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{"/statistics"}, SystemOnlineUserController.class
                .getDeclaredMethod("getStats").getAnnotation(GetMapping.class).value());
        assertEquals(4, SystemOnlineUserController.class.getDeclaredMethods().length);
        assertRevokeContract("revokeSession", RevokeSessionDTO.class, "/revoke");
        assertRevokeContract("revokeAll", RevokeAccountSessionsDTO.class, "/revoke-all");
    }

    @Test
    void revocationDelegatesOnlyOpaqueSessionIdOrAccountId() {
        SystemOnlineUserService service = mock(SystemOnlineUserService.class);
        SystemOnlineUserController controller = new SystemOnlineUserController(service);
        String sessionId = "42.0123456789abcdef0123456789abcdef";
        RevokeSessionDTO sessionRequest = new RevokeSessionDTO();
        sessionRequest.setSessionId(sessionId);
        RevokeAccountSessionsDTO accountRequest = new RevokeAccountSessionsDTO();
        accountRequest.setUserId(42L);
        when(service.revokeSession(sessionId)).thenReturn(true);
        when(service.revokeAll(42L)).thenReturn(true);

        controller.revokeSession(sessionRequest);
        controller.revokeAll(accountRequest);

        verify(service).revokeSession(sessionId);
        verify(service).revokeAll(42L);
        verifyNoMoreInteractions(service);
    }

    private static void assertRevokeContract(String methodName, Class<?> requestType, String path)
            throws Exception {
        var method = SystemOnlineUserController.class.getDeclaredMethod(methodName, requestType);
        assertArrayEquals(new String[]{path}, method.getAnnotation(PostMapping.class).value());
        var parameter = method.getParameters()[0];
        assertNotNull(parameter.getAnnotation(RequestBody.class));
        assertNotNull(parameter.getAnnotation(Valid.class));
        SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
        assertNotNull(permission);
        assertEquals(StpSystem.LOGIN_TYPE, permission.type());
        assertArrayEquals(new String[]{"monitor:onlineUser:forceLogout"}, permission.value());
    }
}
