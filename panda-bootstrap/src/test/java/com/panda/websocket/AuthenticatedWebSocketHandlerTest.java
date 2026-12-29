package com.panda.websocket;

import com.panda.websocket.AuthenticatedWebSocketHandler;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpLogic;
import com.panda.security.auth.SystemSessionAccountValidator;
import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionStore;
import com.panda.security.auth.SystemSessionStore.SessionRecord;
import com.panda.security.auth.SystemSessionStore.TerminalMetadata;
import com.panda.security.auth.TokenFingerprint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Real SystemSessionManager authority, fake transport/store and an advanceable clock; no Redis or sleeps. */
class AuthenticatedWebSocketHandlerTest {

    private static final String SID = "1001." + "a".repeat(32);
    private static final String ACCESS = "system-access";
    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-13T00:00:00Z").toEpochMilli());
    private final AtomicReference<SessionRecord> record = new AtomicReference<>();
    private final AtomicLong accountVersion = new AtomicLong(4L);
    private SystemSessionStore store;
    private SystemSessionAccountValidator validator;
    private TestHandler handler;

    @BeforeEach
    void setUp() {
        store = mock(SystemSessionStore.class);
        validator = mock(SystemSessionAccountValidator.class);
        StpLogic stp = mock(StpLogic.class);
        SaSession tokenSession = mock(SaSession.class);
        when(stp.getLoginIdByToken(ACCESS)).thenReturn(1001L);
        when(stp.getTokenTimeout(ACCESS)).thenReturn(3600L);
        when(stp.getTokenSessionByToken(ACCESS, false)).thenReturn(tokenSession);
        when(tokenSession.get(SystemSessionManager.TOKEN_SESSION_ID_KEY)).thenReturn(SID);
        when(tokenSession.get(SystemSessionManager.TOKEN_AUTH_VERSION_KEY)).thenReturn(4L);
        record.set(record("ACTIVE", clock.millis() + 3_600_000, TokenFingerprint.sha256(ACCESS), 0));
        when(store.find(SID)).thenAnswer(invocation -> record.get());
        doAnswer(invocation -> {
            if ((long) invocation.getArgument(1) != accountVersion.get()) {
                throw new IllegalStateException("authoritative account version changed");
            }
            return null;
        }).when(validator).validate(anyLong(), anyLong());
        SystemSessionManager manager = new SystemSessionManager(store, validator, event -> {}, clock, () -> stp);
        handler = new TestHandler(manager);
    }

    @AfterEach
    void tearDown() {
        handler.destroy();
    }

    @Test
    void saTokenMappingAloneCannotAuthenticateWithoutAuthoritativeSessionRecord() throws Exception {
        record.set(null);
        WebSocketSession socket = socket("mapping-only");
        handler.afterConnectionEstablished(socket);
        handler.handleTextMessage(socket, new TextMessage(ACCESS));
        verify(socket).close(CloseStatus.NOT_ACCEPTABLE);
        verify(socket, never()).sendMessage(any());
        assertFalse(handler.isAuthenticated(socket.getId()));
    }

    @Test
    void missedPubSubCannotKeepIdleConnectionPastAbsoluteSessionExpiry() throws Exception {
        record.set(record("ACTIVE", clock.millis() + 1_000, TokenFingerprint.sha256(ACCESS), 0));
        WebSocketSession socket = authenticate("absolute-expiry");
        clearInvocations(socket);
        clock.advance(Duration.ofSeconds(2));
        handler.verifyAuthenticatedSessions();
        verify(socket).close(CloseStatus.POLICY_VIOLATION);
        verify(socket, never()).sendMessage(any());
        assertFalse(handler.isAuthenticated(socket.getId()));
    }

    @Test
    void rotatedPreviousAccessWorksOnlyInsideThirtySecondOverlapEvenWhenSaMappingStillExists() throws Exception {
        record.set(record("ACTIVE", clock.millis() + 3_600_000,
                TokenFingerprint.sha256("new-system-access"), clock.millis() + 30_000));
        WebSocketSession socket = authenticate("previous-access");
        handler.handleTextMessage(socket, new TextMessage("ping"));
        clearInvocations(socket);
        clock.advance(Duration.ofSeconds(31));
        handler.handleTextMessage(socket, new TextMessage("ping"));
        verify(socket).close(CloseStatus.POLICY_VIOLATION);
        verify(socket, never()).sendMessage(any());
    }

    @Test
    void databaseVersionChangeClosesCompletelyIdleConnectionWithoutRevocationDelivery() throws Exception {
        WebSocketSession socket = authenticate("account-version");
        clearInvocations(socket);
        accountVersion.incrementAndGet();
        handler.verifyAuthenticatedSessions();
        verify(socket).close(CloseStatus.POLICY_VIOLATION);
        assertFalse(handler.isAuthenticated(socket.getId()));
    }

    @Test
    void authorityStorageFailureFailsClosedOnIdleVerification() throws Exception {
        WebSocketSession socket = authenticate("redis-failure");
        when(store.find(SID)).thenThrow(new IllegalStateException("Redis unavailable"));
        handler.verifyAuthenticatedSessions();
        verify(socket).close(CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void databaseFailureFailsClosedBeforeOutboundPush() throws Exception {
        WebSocketSession socket = authenticate("db-failure");
        clearInvocations(socket);
        doThrow(new IllegalStateException("DB unavailable")).when(validator).validate(1001L, 4L);
        handler.push(socket);
        verify(socket).close(CloseStatus.POLICY_VIOLATION);
        verify(socket, never()).sendMessage(any());
    }

    @Test
    void revokedRecordCannotDispatchIgnoredBusinessFrameOrPing() throws Exception {
        WebSocketSession socket = authenticate("revoked-business");
        record.set(record("REVOKED", clock.millis() + 3_600_000, TokenFingerprint.sha256(ACCESS), 0));
        clearInvocations(socket);
        handler.handleTextMessage(socket, new TextMessage("business"));
        assertEquals(0, handler.businessFrames.get());
        verify(socket).close(CloseStatus.POLICY_VIOLATION);
        verify(socket, never()).sendMessage(any());
    }

    @Test
    void concurrentRevokeDuringPostRegistrationValidationCannotSendAckOrResurrectBinding() throws Exception {
        CountDownLatch registeredValidation = new CountDownLatch(1);
        CountDownLatch releaseValidation = new CountDownLatch(1);
        AtomicInteger validations = new AtomicInteger();
        doAnswer(invocation -> {
            if (validations.incrementAndGet() == 2) {
                registeredValidation.countDown();
                if (!releaseValidation.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("test validation release timeout");
                }
            }
            return null;
        }).when(validator).validate(1001L, 4L);
        WebSocketSession socket = socket("register-revoke-race");
        handler.afterConnectionEstablished(socket);
        CompletableFuture<Void> auth = CompletableFuture.runAsync(() ->
                handler.handleTextMessage(socket, new TextMessage(ACCESS)));
        try {
            assertTrue(registeredValidation.await(5, TimeUnit.SECONDS));
            assertTrue(handler.isAuthenticated(socket.getId()));
            record.set(record("REVOKED", clock.millis() + 3_600_000, TokenFingerprint.sha256(ACCESS), 0));
            handler.closeBySessionId(SID);
        } finally {
            releaseValidation.countDown();
        }
        auth.get(5, TimeUnit.SECONDS);
        assertFalse(handler.isAuthenticated(socket.getId()));
        verify(socket, atLeastOnce()).close(CloseStatus.POLICY_VIOLATION);
        verify(socket, never()).sendMessage(any());
    }

    @Test
    void revocationBeforeRegistrationIsCaughtByAuthorityRereadEvenIfNoBindingExistedForEvent() throws Exception {
        doAnswer(invocation -> {
            record.set(record("REVOKED", clock.millis() + 3_600_000, TokenFingerprint.sha256(ACCESS), 0));
            handler.closeBySessionId(SID);
            return null;
        }).when(validator).validate(1001L, 4L);
        WebSocketSession socket = socket("pre-register-race");
        handler.afterConnectionEstablished(socket);
        handler.handleTextMessage(socket, new TextMessage(ACCESS));
        assertFalse(handler.isAuthenticated(socket.getId()));
        verify(socket).close(CloseStatus.NOT_ACCEPTABLE);
        verify(socket, never()).sendMessage(any());
    }

    @Test
    void transportCloseDuringFirstAuthorityCheckCannotBeUndoneByLateRegistration() throws Exception {
        WebSocketSession socket = socket("close-register-race");
        doAnswer(invocation -> {
            handler.afterConnectionClosed(socket, CloseStatus.NORMAL);
            return null;
        }).when(validator).validate(1001L, 4L);
        handler.afterConnectionEstablished(socket);
        handler.handleTextMessage(socket, new TextMessage(ACCESS));
        assertFalse(handler.isAuthenticated(socket.getId()));
        verify(socket, never()).sendMessage(any());
    }

    @Test
    void sessionRevocationClosesOnlyStableSidAndAccountVersionClosesOnlyOlderBindings() throws Exception {
        WebSocketSession socket = authenticate("stable-sid");
        handler.closeBySessionId("1001." + "b".repeat(32));
        handler.closeByAccountVersion(2002L, 5L);
        handler.closeByAccountVersion(1001L, 4L);
        assertTrue(handler.isAuthenticated(socket.getId()));
        verify(socket, never()).close(any());
        handler.closeByAccountVersion(1001L, 5L);
        verify(socket).close(CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void idleReaperRemovesOnlyStaleConnectionsAndPeriodicAuthorityChecksDoNotRefreshActivity() throws Exception {
        WebSocketSession stale = authenticate("stale");
        WebSocketSession fresh = authenticate("fresh");
        @SuppressWarnings("unchecked")
        Map<String, Long> activity = (Map<String, Long>) ReflectionTestUtils.getField(handler, "lastActiveAt");
        activity.put(stale.getId(), System.currentTimeMillis() - Duration.ofMinutes(10).toMillis());
        handler.verifyAuthenticatedSessions();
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

    private SessionRecord record(String state, long absoluteExpiry, String currentAccess, long previousExpiry) {
        return new SessionRecord(SID, 1001L, 4L, 0, state, clock.millis(), absoluteExpiry,
                absoluteExpiry, clock.millis(), "refresh-digest", currentAccess, clock.millis() + 3_600_000,
                previousExpiry > 0 ? TokenFingerprint.sha256(ACCESS) : "", previousExpiry, "", 0,
                new TerminalMetadata("browser", "system-user", "System User", "127.0.0.1", "test"));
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
        private void push(WebSocketSession session) { sendMessage(session, new TextMessage("push")); }
    }

    private static final class MutableClock extends Clock {
        private final AtomicLong millis;
        private MutableClock(long millis) { this.millis = new AtomicLong(millis); }
        private void advance(Duration duration) { millis.addAndGet(duration.toMillis()); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(millis()); }
        @Override public long millis() { return millis.get(); }
    }
}
