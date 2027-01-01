package com.panda.log.interfaces.event;

import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.crypto.SecureUtil;
import com.panda.log.application.login.LoginLogAsyncWriter;
import com.panda.log.application.login.LoginLogEvent;
import com.panda.security.auth.StpSystem;
import com.panda.security.auth.SystemSessionManager;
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
import static org.mockito.Mockito.verifyNoInteractions;

/** 审计只观察 Sa-Token 官方会话生命周期；写入失败不能反向影响认证状态。 */
@ExtendWith(MockitoExtension.class)
class LoginLogEventListenerTest {

    private static final String REFRESH_TOKEN = "test-long-token";

    @Mock
    private LoginLogAsyncWriter loginLogAsyncWriter;

    @Test
    void longSessionLoginCapturesTerminalSnapshot() {
        var parameter = new SaLoginParameter().setTerminalExtra("username", "operator")
                .setTerminalExtra("realName", "Operator").setTerminalExtra("clientIp", "203.0.113.10")
                .setTerminalExtra("userAgent", "Mozilla/5.0");

        listener().doLogin(SystemSessionManager.REFRESH_LOGIN_TYPE, 1001L, REFRESH_TOKEN, parameter);

        ArgumentCaptor<LoginLogEvent> audit = ArgumentCaptor.forClass(LoginLogEvent.class);
        verify(loginLogAsyncWriter).writeLoginLog(audit.capture());
        LoginLogEvent captured = audit.getValue();
        assertEquals(1001L, captured.getLoginId());
        assertEquals("operator", captured.getUsername());
        assertEquals("Operator", captured.getRealName());
        assertEquals(REFRESH_TOKEN, captured.getTokenValue());
        assertEquals(LoginLogEvent.EventType.LOGIN, captured.getEventType());
        assertEquals("203.0.113.10", captured.getClientIp());
    }

    @Test
    void closureCallbacksHashTokenOnceAndPassFingerprint() {
        listener().doLogout(SystemSessionManager.REFRESH_LOGIN_TYPE, "1001", REFRESH_TOKEN);

        verify(loginLogAsyncWriter).writeLogoutLogByFingerprint(eq(1001L), eq(null), eq(SecureUtil.sha256(REFRESH_TOKEN)),
                eq(LoginLogEvent.EventType.LOGOUT), any(LocalDateTime.class), eq("退出登录"));
    }

    @Test
    void replacedCallbackUsesReplacedEventType() {
        listener().doReplaced(SystemSessionManager.REFRESH_LOGIN_TYPE, "1001", REFRESH_TOKEN);

        verify(loginLogAsyncWriter).writeLogoutLogByFingerprint(eq(1001L), eq(null), eq(SecureUtil.sha256(REFRESH_TOKEN)),
                eq(LoginLogEvent.EventType.REPLACED), any(LocalDateTime.class), eq("被顶下线"));
    }

    @Test
    void renewingShortCredentialsDoesNotCreateOrCloseLoginAudit() {
        listener().doLogin(StpSystem.LOGIN_TYPE, 1001L, "test-short-token", new SaLoginParameter());
        listener().doLogout(StpSystem.LOGIN_TYPE, 1001L, "test-short-token");

        verifyNoInteractions(loginLogAsyncWriter);
    }

    @Test
    void auditObserverFailureCannotUndoCompletedAuthentication() {
        doThrow(new IllegalStateException("storage unavailable")).when(loginLogAsyncWriter).writeLoginLog(any());

        assertDoesNotThrow(() -> listener().doLogin(SystemSessionManager.REFRESH_LOGIN_TYPE, 1001L, REFRESH_TOKEN,
                new SaLoginParameter()));
        assertDoesNotThrow(() -> listener().doLogout(SystemSessionManager.REFRESH_LOGIN_TYPE, 1001L, REFRESH_TOKEN));
    }

    @Test
    void kickoutCallbackClosesLongSessionAudit() {
        listener().doKickout(SystemSessionManager.REFRESH_LOGIN_TYPE, 1001L, REFRESH_TOKEN);

        verify(loginLogAsyncWriter).writeLogoutLogByFingerprint(eq(1001L), eq(null), eq(SecureUtil.sha256(REFRESH_TOKEN)),
                eq(LoginLogEvent.EventType.KICKOUT), any(LocalDateTime.class), eq("被踢下线"));
    }

    private LoginLogEventListener listener() {
        return new LoginLogEventListener(loginLogAsyncWriter);
    }
}
