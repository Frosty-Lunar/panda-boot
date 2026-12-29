package com.panda.security.auth;

import com.panda.security.auth.TokenFingerprint;
import com.panda.security.auth.SystemSessionStore;
import com.panda.security.auth.SystemSessionRevokedEvent;
import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionAccountValidator;
import com.panda.security.auth.StpSystem;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpLogic;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static com.panda.security.auth.SystemSessionStore.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SystemSessionManagerTest {
    private static final String SID = "7.0123456789abcdef0123456789abcdef";
    private static final long NOW = 1_800_000_000_000L;
    private final SystemSessionStore store = mock(SystemSessionStore.class);
    private final SystemSessionAccountValidator validator = mock(SystemSessionAccountValidator.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final StpLogic logic = mock(StpLogic.class);
    private final SystemSessionManager manager = new SystemSessionManager(store, validator, events,
            Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC), () -> logic);

    @Test
    void validTokenChecksAuthoritativeAccountEveryTimeWithoutPositiveCache() {
        bindToken();
        when(store.find(SID)).thenReturn(record("ACTIVE", TokenFingerprint.sha256("access")));
        assertEquals(new SystemSessionManager.SessionIdentity(SID, 7, 4), manager.requireActive("access"));
        assertEquals(7, manager.requireActive("access").userId());
        verify(validator, times(2)).validate(7, 4);
        verify(store, times(4)).find(SID);
    }

    @Test
    void tokenPreparedBeforePublicationIsNotAuthorized() {
        bindToken();
        when(store.find(SID)).thenReturn(record("ACTIVE", TokenFingerprint.sha256("old-access")));
        assertThrows(NotLoginException.class, () -> manager.requireActive("access"));
        verifyNoInteractions(validator);
    }

    @Test
    void revokeDuringSlowAccountValidationIsRejectedByFinalRedisRead() {
        bindToken();
        when(store.find(SID)).thenReturn(record("ACTIVE", TokenFingerprint.sha256("access")),
                record("REVOKED", TokenFingerprint.sha256("access")));
        assertThrows(NotLoginException.class, () -> manager.requireActive("access"));
        verify(validator).validate(7, 4);
    }

    @Test
    void accountVersionMismatchAndInfrastructureFailureNeverAuthorize() {
        bindToken();
        when(store.find(SID)).thenReturn(record("ACTIVE", TokenFingerprint.sha256("access")));
        doThrow(new IllegalStateException("DB unavailable")).when(validator).validate(7, 4);
        assertThrows(IllegalStateException.class, () -> manager.requireActive("access"));
    }

    @Test
    void redisFailureNeverFallsBackToSaLogin() {
        bindToken();
        when(store.find(SID)).thenThrow(new IllegalStateException("Redis unavailable"));
        assertThrows(IllegalStateException.class, () -> manager.requireActive("access"));
    }

    @Test
    void malformedAndWrongDomainRefreshCredentialsFailBeforeStorage() {
        for (String token : new String[]{null, "", "  ", "legacy-temp-token", "user.7.secret", "7.bad.secret"}) {
            assertThrows(NotLoginException.class, () -> manager.rotate(token, null));
        }
        verifyNoInteractions(store, validator);
        NotLoginException error = assertThrows(NotLoginException.class, () -> manager.rotate("invalid", null));
        assertEquals(StpSystem.LOGIN_TYPE, error.getLoginType());
        assertEquals(NotLoginException.INVALID_TOKEN, error.getType());
    }

    @Test
    void revokeRetriesRevisionConflictsAndEmitsOnlyAfterCommit() {
        SessionRecord active = record("ACTIVE", "fingerprint");
        when(store.find(SID)).thenReturn(active);
        when(store.revoke(eq(SID), eq(0L), anyLong())).thenReturn(false, true);
        assertTrue(manager.revokeSession(SID));
        var order = inOrder(store, events);
        order.verify(store).find(SID);
        order.verify(store).revoke(SID, 0, NOW);
        order.verify(store).find(SID);
        order.verify(store).revoke(SID, 0, NOW);
        order.verify(events).publishEvent(new SystemSessionRevokedEvent(SID));
    }

    @Test
    void alreadyTerminalRevokeIsIdempotentAndMissingNeverRecreates() {
        when(store.find(SID)).thenReturn(record("REVOKED", "fp"), (SessionRecord) null);
        assertTrue(manager.revokeSession(SID));
        assertFalse(manager.revokeSession(SID));
        verify(store, never()).create(any(), any());
        verify(events).publishEvent(new SystemSessionRevokedEvent(SID));
        verifyNoMoreInteractions(events);
    }

    @Test
    void observerFailureDoesNotReverseTerminalAuthority() {
        when(store.find(SID)).thenReturn(record("ACTIVE", "fp"));
        when(store.revoke(eq(SID), eq(0L), anyLong())).thenReturn(true);
        doThrow(new IllegalStateException("audit unavailable")).when(events).publishEvent(any(Object.class));
        assertTrue(manager.revokeSession(SID));
    }

    private void bindToken() {
        when(logic.getLoginIdByToken("access")).thenReturn(7L);
        when(logic.getTokenTimeout("access")).thenReturn(60L);
        SaSession session = mock(SaSession.class);
        when(logic.getTokenSessionByToken("access", false)).thenReturn(session);
        when(session.get(SystemSessionManager.TOKEN_SESSION_ID_KEY)).thenReturn(SID);
        when(session.get(SystemSessionManager.TOKEN_AUTH_VERSION_KEY)).thenReturn(4L);
    }
    private static SessionRecord record(String state, String access) {
        return new SessionRecord(SID, 7, 4, 0, state, NOW-1000, NOW+100_000, NOW+90_000, NOW,
                "digest", access, NOW+60_000, "", 0, "", 0,
                new TerminalMetadata("device", "user", "User", "127.0.0.1", "agent"));
    }
}
