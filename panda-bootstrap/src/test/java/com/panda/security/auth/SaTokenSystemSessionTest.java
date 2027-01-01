package com.panda.security.auth;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.dao.SaTokenDaoDefaultImpl;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpLogic;
import cn.hutool.crypto.SecureUtil;
import com.panda.security.auth.SystemSessionManager.TerminalMetadata;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SaTokenSystemSessionTest {
    private static final long USER_ID = 1001L;
    private final SystemSessionManager sessions = new SystemSessionManager();
    private SaTokenDao originalDao;

    @BeforeEach
    void useInMemorySaTokenDao() {
        originalDao = SaManager.getSaTokenDao();
        SaManager.setSaTokenDao(new SaTokenDaoDefaultImpl());
    }

    @AfterEach
    void restoreSaTokenDao() {
        SaManager.setSaTokenDao(originalDao);
    }

    @Test
    void refreshWorksAfterAccessExpiresWithoutRotatingTheRefreshToken() {
        var issued = sessions.issue(USER_ID, metadata("browser-1"));
        var identity = sessions.requireActive(issued.accessToken());
        var access = StpSystem.getStpLogic();
        assertThrows(NotLoginException.class, () -> sessions.requireActive(issued.refreshToken()));
        assertThrows(NotLoginException.class, () -> sessions.refresh(issued.accessToken(), "browser-1", id -> true));
        access.deleteTokenToIdMapping(issued.accessToken());
        assertThrows(NotLoginException.class, () -> sessions.requireActive(issued.accessToken()));

        var renewed = sessions.refresh(issued.refreshToken(), "browser-1", id -> id == USER_ID);

        assertNotEquals(issued.accessToken(), renewed.accessToken());
        assertEquals(issued.refreshToken(), renewed.refreshToken());
        assertEquals(identity, sessions.requireActive(renewed.accessToken()));
        assertEquals(renewed.accessToken(),
                sessions.refresh(issued.refreshToken(), "browser-1", id -> true).accessToken());
        var terminal = sessions.listAllTerminals(10).getFirst();
        assertEquals(identity.sessionId(), terminal.sessionId());
        assertEquals("browser-1", terminal.deviceId());
        assertNotEquals(renewed.accessToken(), terminal.sessionId());
        assertNotEquals(renewed.refreshToken(), terminal.sessionId());
        assertTrue(sessions.isOnline(USER_ID, SecureUtil.sha256(issued.refreshToken())));
    }

    @Test
    void refreshingRequiresTheOriginalDeviceAndAnEnabledAccount() {
        var issued = sessions.issue(USER_ID, metadata("browser-1"));
        assertThrows(NotLoginException.class, () -> sessions.refresh(issued.refreshToken(), null, id -> true));
        assertThrows(NotLoginException.class, () -> sessions.refresh(issued.refreshToken(), "other", id -> true));
        assertThrows(NotLoginException.class, () -> sessions.refresh(issued.refreshToken(), "browser-1", id -> false));
    }

    @Test
    void accessCannotOutliveTheRemainingRefreshSession() {
        var issued = sessions.issue(USER_ID, metadata("browser-1"));
        var refreshLogic = SaManager.getStpLogic(SystemSessionManager.REFRESH_LOGIN_TYPE);
        refreshLogic.getSaTokenDao().updateTimeout(refreshLogic.splicingKeyTokenValue(issued.refreshToken()), 60);
        StpSystem.getStpLogic().deleteTokenToIdMapping(issued.accessToken());

        var renewed = sessions.refresh(issued.refreshToken(), "browser-1", id -> true);

        assertTrue(renewed.expiresTime() > 0 && renewed.expiresTime() <= 60);
    }

    @Test
    void replacingOrRevokingASessionRemovesBothCredentialsWithoutAffectingAnotherDevice() {
        var first = sessions.issue(USER_ID, metadata("browser-1"));
        var other = sessions.issue(USER_ID, metadata("browser-2"));
        var replacement = sessions.issue(USER_ID, metadata("browser-1"));

        assertInvalidated(first, "browser-1");
        var identity = sessions.requireActive(replacement.accessToken());
        assertTrue(sessions.revokeSession(identity.sessionId()));
        assertInvalidated(replacement, "browser-1");
        assertEquals(other.accessToken(), sessions.refresh(other.refreshToken(), "browser-2", id -> true).accessToken());

        sessions.logout(other.accessToken());
        assertInvalidated(other, "browser-2");
        assertTrue(sessions.listAllTerminals(10).isEmpty());
    }

    @Test
    void accountRevocationAlsoClosesSessionsWhoseAccessTokenAlreadyExpired() {
        var expiredAccess = sessions.issue(USER_ID, metadata("browser-1"));
        var active = sessions.issue(USER_ID, metadata("browser-2"));
        StpSystem.getStpLogic().deleteTokenToIdMapping(expiredAccess.accessToken());

        assertTrue(sessions.revokeAll(USER_ID));

        assertInvalidated(expiredAccess, "browser-1");
        assertInvalidated(active, "browser-2");
        assertFalse(sessions.revokeAll(USER_ID));
    }

    private void assertInvalidated(SystemSessionManager.IssuedTokens tokens, String deviceId) {
        assertThrows(NotLoginException.class, () -> sessions.requireActive(tokens.accessToken()));
        assertThrows(NotLoginException.class, () -> sessions.refresh(tokens.refreshToken(), deviceId, id -> true));
    }

    private static TerminalMetadata metadata(String deviceId) {
        return new TerminalMetadata(deviceId, "operator", "Operator", "127.0.0.1", null);
    }
}
