package com.panda.system.application.service.auth;

import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionStore.TerminalMetadata;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** System-only refresh facade; credentials are bound to authoritative SIDs and never stored in cleartext. */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {
    public static final long REFRESH_TOKEN_TIMEOUT_SECONDS = SystemSessionManager.REFRESH_TIMEOUT_SECONDS;
    private final SystemSessionManager sessions;

    public SystemSessionManager.IssuedTokens issue(long userId, long expectedAuthVersion, TerminalMetadata metadata) {
        return sessions.open(userId, expectedAuthVersion, metadata);
    }

    public SystemSessionManager.IssuedTokens rotate(String refreshToken, String deviceId) {
        return sessions.rotate(refreshToken, deviceId);
    }

    public boolean revokeAccessSession(String accessToken) {
        return sessions.revokeAccessSession(accessToken);
    }
}
