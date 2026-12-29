package com.panda.websocket.push;

import com.panda.system.interfaces.websocket.push.MonitorTopicAuthorizer;
import com.panda.system.interfaces.websocket.push.MonitorTopic;
import com.panda.security.auth.SystemSessionManager;
import cn.dev33.satoken.stp.StpLogic;
import com.panda.security.auth.StpSystem;
import com.panda.security.auth.SystemSessionManager.SessionIdentity;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MonitorTopicAuthorizerTest {

    private final MonitorTopicAuthorizer authorizer = new MonitorTopicAuthorizer();
    private final SessionIdentity identity = new SessionIdentity("1001." + "a".repeat(32), 1001L, 4L);

    @Test
    void checksSystemPermissionForValidatedIdentityWithoutResolvingSaTokenMapping() {
        StpLogic logic = mock(StpLogic.class);
        try (MockedStatic<StpSystem> stp = mockStatic(StpSystem.class)) {
            stp.when(StpSystem::getStpLogic).thenReturn(logic);
            when(logic.hasPermission(1001L, MonitorTopic.SYSTEM.permission())).thenReturn(true);
            assertEquals(MonitorTopicAuthorizer.Access.ALLOWED, authorizer.checkTopic(identity, MonitorTopic.SYSTEM));
            verify(logic).hasPermission(1001L, MonitorTopic.SYSTEM.permission());
            verify(logic, never()).getLoginIdByToken(anyString());
        }
    }

    @Test
    void missingPermissionIsDeniedAndPermissionBackendFailureIsFailClosed() {
        StpLogic logic = mock(StpLogic.class);
        try (MockedStatic<StpSystem> stp = mockStatic(StpSystem.class)) {
            stp.when(StpSystem::getStpLogic).thenReturn(logic);
            assertEquals(MonitorTopicAuthorizer.Access.PERMISSION_DENIED, authorizer.checkTopic(identity, MonitorTopic.CACHE));
            when(logic.hasPermission(1001L, MonitorTopic.CACHE.permission()))
                    .thenThrow(new IllegalStateException("permission backend unavailable"));
            assertEquals(MonitorTopicAuthorizer.Access.TOKEN_INVALID, authorizer.checkTopic(identity, MonitorTopic.CACHE));
        }
        assertEquals(MonitorTopicAuthorizer.Access.TOKEN_INVALID, authorizer.checkTopic(null, MonitorTopic.CACHE));
    }
}
