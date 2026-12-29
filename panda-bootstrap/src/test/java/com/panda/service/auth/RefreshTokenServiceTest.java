package com.panda.service.auth;

import com.panda.system.application.service.auth.RefreshTokenService;
import com.panda.security.auth.SystemSessionStore;
import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionStore.TerminalMetadata;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

/** Facade contract; actual Redis atomicity is covered by RedisSystemSessionLifecycleIntegrationTest. */
class RefreshTokenServiceTest {
    @Test
    void issueDelegatesExpectedVersionAndMetadataWithoutLegacyTempTokens() {
        SystemSessionManager manager = mock(SystemSessionManager.class);
        RefreshTokenService service = new RefreshTokenService(manager);
        TerminalMetadata metadata = new TerminalMetadata("device", "name", "Name", "127.0.0.1", "agent");
        SystemSessionManager.IssuedTokens tokens = new SystemSessionManager.IssuedTokens("sid", 7, 3, "access", 60, "refresh");
        when(manager.open(7, 3, metadata)).thenReturn(tokens);
        assertSame(tokens, service.issue(7, 3, metadata));
        verify(manager).open(7, 3, metadata);
    }

    @Test
    void rotateAndRevokeAreStrictManagerOperations() {
        SystemSessionManager manager = mock(SystemSessionManager.class);
        RefreshTokenService service = new RefreshTokenService(manager);
        SystemSessionManager.IssuedTokens tokens = new SystemSessionManager.IssuedTokens("sid", 7, 3, "access", 60, "next");
        when(manager.rotate("refresh", "device")).thenReturn(tokens);
        when(manager.revokeAccessSession("access")).thenReturn(true);
        assertSame(tokens, service.rotate("refresh", "device"));
        assertTrue(service.revokeAccessSession("access"));
    }
}
