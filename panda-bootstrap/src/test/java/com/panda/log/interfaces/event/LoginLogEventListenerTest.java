package com.panda.log.interfaces.event;

import com.panda.log.interfaces.event.LoginLogEventListener;
import com.panda.log.application.login.LoginLogAsyncWriter;
import com.panda.log.application.login.LoginLogEvent;
import com.panda.security.auth.SystemSessionEstablishedEvent;
import com.panda.security.auth.SystemSessionStore;
import com.panda.security.auth.SystemSessionTerminatedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class LoginLogEventListenerTest {

    @Mock
    private LoginLogAsyncWriter loginLogAsyncWriter;

    @Test
    void completedSessionEventCapturesAuditSnapshotWithRawAccessToken() {
        listener().onSessionEstablished(new SystemSessionEstablishedEvent(
                "session-1", 1001L, "raw-access-token", 3L, metadata(), true));

        ArgumentCaptor<LoginLogEvent> audit = ArgumentCaptor.forClass(LoginLogEvent.class);
        verify(loginLogAsyncWriter).writeLoginLog(audit.capture());
        LoginLogEvent captured = audit.getValue();
        assertEquals(1001L, captured.getLoginId());
        assertEquals("operator", captured.getUsername());
        assertEquals("Operator", captured.getRealName());
        assertEquals("raw-access-token", captured.getTokenValue());
        assertEquals(LoginLogEvent.EventType.LOGIN, captured.getEventType());
        assertEquals("203.0.113.10", captured.getClientIp());
    }

    @Test
    void terminalSessionEventPassesFingerprintsWithoutHashingTwice() {
        listener().onSessionTerminated(new SystemSessionTerminatedEvent(
                sessionRecord("session-1", "fp-current", "fp-previous"), "REPLACED"));

        verify(loginLogAsyncWriter).writeLogoutLogByFingerprint(eq(1001L), eq("operator"),
                eq("fp-current"), eq(LoginLogEvent.EventType.REPLACED), any(LocalDateTime.class), eq("被顶下线"));
        verify(loginLogAsyncWriter).writeLogoutLogByFingerprint(eq(1001L), eq("operator"),
                eq("fp-previous"), eq(LoginLogEvent.EventType.REPLACED), any(LocalDateTime.class), eq("被顶下线"));
    }

    @Test
    void terminalSessionWithoutPreviousFingerprintOnlyClosesCurrentAccess() {
        listener().onSessionTerminated(new SystemSessionTerminatedEvent(
                sessionRecord("session-1", "fp-current", null), "LOGOUT"));

        verify(loginLogAsyncWriter).writeLogoutLogByFingerprint(eq(1001L), eq("operator"),
                eq("fp-current"), eq(LoginLogEvent.EventType.LOGOUT), any(LocalDateTime.class), eq("会话已撤销"));
    }

    @Test
    void auditObserverFailureCannotUndoCompletedAuthentication() {
        doThrow(new IllegalStateException("storage unavailable")).when(loginLogAsyncWriter).writeLoginLog(any());

        assertDoesNotThrow(() -> listener().onSessionEstablished(new SystemSessionEstablishedEvent(
                "session-1", 1001L, "raw-access-token", 3L, metadata(), false)));
    }

    private LoginLogEventListener listener() {
        return new LoginLogEventListener(loginLogAsyncWriter);
    }

    private static SystemSessionStore.TerminalMetadata metadata() {
        return new SystemSessionStore.TerminalMetadata("device-1", "operator", "Operator",
                "203.0.113.10", "Mozilla/5.0");
    }

    private static SystemSessionStore.SessionRecord sessionRecord(String sessionId,
                                                                  String accessFingerprint,
                                                                  String previousFingerprint) {
        return new SystemSessionStore.SessionRecord(sessionId, 1001L, 3L, 4L, "TERMINATED",
                1000L, 2000L, 3000L, 1500L, "refresh-digest",
                accessFingerprint, 2000L, previousFingerprint, 1500L, "", 0, metadata());
    }
}
