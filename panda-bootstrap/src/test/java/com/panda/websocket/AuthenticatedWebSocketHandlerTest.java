package com.panda.websocket;

import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionManager.SessionIdentity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Mocked session-manager authority, fake transport; no Redis, DB or sleeps. */
class AuthenticatedWebSocketHandlerTest {

    private static final String ACCESS = "system-access-token-0001";
    private static final String SESSION_ID = "1001." + "a".repeat(32);
    private static final SessionIdentity IDENTITY = new SessionIdentity(SESSION_ID, 1001L);
    private SystemSessionManager manager;
    private TestHandler handler;

    @BeforeEach
    void setUp() {
        manager = mock(SystemSessionManager.class);
        when(manager.requireActive(ACCESS)).thenReturn(IDENTITY);
        handler = new TestHandler(manager);
    }

    @AfterEach
    void tearDown() {
        handler.destroy();
    }

    @Test
    void invalidTokenCannotAuthenticate() throws Exception {
        when(manager.requireActive("bad")).thenThrow(new IllegalStateException("expired"));
        WebSocketSession socket = socket("invalid");
        handler.afterConnectionEstablished(socket);
        handler.handleTextMessage(socket, new TextMessage("bad"));
        verify(socket).close(CloseStatus.NOT_ACCEPTABLE);
        verify(socket, never()).sendMessage(any());
        assertFalse(handler.isAuthenticated(socket.getId()));
    }

    @Test
    void authenticatedConnectionReceivesAckAndPongAndBusinessFrames() throws Exception {
        WebSocketSession socket = authenticate("happy");
        verify(socket).sendMessage(new TextMessage("AUTHENTICATED"));
        handler.handleTextMessage(socket, new TextMessage("ping"));
        verify(socket).sendMessage(new TextMessage("pong"));
        handler.handleTextMessage(socket, new TextMessage("business"));
        assertEquals(1, handler.businessFrames.get());
        verify(socket, never()).close(any());
    }

    @Test
    void revokedTokenClosesConnectionOnNextFrame() throws Exception {
        WebSocketSession socket = authenticate("revoked");
        clearInvocations(socket);
        when(manager.requireActive(ACCESS)).thenThrow(new IllegalStateException("kicked"));
        handler.handleTextMessage(socket, new TextMessage("business"));
        assertEquals(0, handler.businessFrames.get());
        verify(socket).close(CloseStatus.POLICY_VIOLATION);
        verify(socket, never()).sendMessage(any());
        assertFalse(handler.isAuthenticated(socket.getId()));
    }

    @Test
    void authorityStorageFailureFailsClosedOnIdleVerification() throws Exception {
        WebSocketSession socket = authenticate("redis-failure");
        clearInvocations(socket);
        when(manager.requireActive(ACCESS)).thenThrow(new IllegalStateException("Redis unavailable"));
        handler.verifyAuthenticatedSessions();
        verify(socket).close(CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void revocationBeforeRegistrationIsCaughtBySecondAuthorityRead() throws Exception {
        WebSocketSession socket = socket("pre-register-race");
        AtomicInteger reads = new AtomicInteger();
        when(manager.requireActive(ACCESS)).thenAnswer(invocation -> {
            if (reads.incrementAndGet() == 2) {
                handler.closeBySessionId(SESSION_ID);
            }
            return IDENTITY;
        });
        handler.afterConnectionEstablished(socket);
        handler.handleTextMessage(socket, new TextMessage(ACCESS));
        assertFalse(handler.isAuthenticated(socket.getId()));
        verify(socket, never()).sendMessage(any());
    }

    @Test
    void sessionRevocationClosesOnlyTheMatchingSession() throws Exception {
        WebSocketSession socket = authenticate("stable");
        handler.closeBySessionId(ACCESS);
        handler.closeByUserId(2002L);
        assertTrue(handler.isAuthenticated(socket.getId()));
        verify(socket, never()).close(any());
        handler.closeBySessionId(SESSION_ID);
        verify(socket).close(CloseStatus.POLICY_VIOLATION);
        assertFalse(handler.isAuthenticated(socket.getId()));
    }

    @Test
    void idleReaperRemovesOnlyStaleConnections() throws Exception {
        WebSocketSession stale = authenticate("stale");
        WebSocketSession fresh = authenticate("fresh");
        @SuppressWarnings("unchecked")
        Map<String, Long> activity = (Map<String, Long>) ReflectionTestUtils.getField(handler, "lastActiveAt");
        activity.put(stale.getId(), System.currentTimeMillis() - Duration.ofMinutes(10).toMillis());
        handler.reclaimIdleSessions();
        verify(stale).close(CloseStatus.GOING_AWAY);
        verify(fresh, never()).close(any());
        assertFalse(handler.isAuthenticated(stale.getId()));
        assertTrue(handler.isAuthenticated(fresh.getId()));
    }

    private WebSocketSession authenticate(String id) {
        WebSocketSession socket = socket(id);
        handler.afterConnectionEstablished(socket);
        handler.handleTextMessage(socket, new TextMessage(ACCESS));
        assertTrue(handler.isAuthenticated(id));
        return socket;
    }

    private WebSocketSession socket(String id) {
        WebSocketSession socket = mock(WebSocketSession.class);
        when(socket.getId()).thenReturn(id);
        when(socket.isOpen()).thenReturn(true);
        return socket;
    }

    private static final class TestHandler extends AuthenticatedWebSocketHandler {
        private final AtomicInteger businessFrames = new AtomicInteger();
        private TestHandler(SystemSessionManager manager) { super("ws-strict-test-", manager); }
        @Override protected String endpointName() { return "test"; }
        @Override protected void authenticate(WebSocketSession session, String accessToken) {
            if (registerAuthenticatedSession(session, accessToken) != null) {
                sendMessage(session, new TextMessage("AUTHENTICATED"));
            }
        }
        @Override protected void handleAuthenticatedMessage(WebSocketSession session, String payload) {
            businessFrames.incrementAndGet();
        }
        @Override protected void onSessionCleanup(String sessionId) {}
        @Override protected void onShutdown() {}
    }
}
