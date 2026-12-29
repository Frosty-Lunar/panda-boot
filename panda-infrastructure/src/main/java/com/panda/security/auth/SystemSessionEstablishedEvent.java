package com.panda.security.auth;

/** Observational event emitted only after publication and final eligibility validation. */
public record SystemSessionEstablishedEvent(String sessionId, long userId, String accessToken, long authVersion,
                                            SystemSessionStore.TerminalMetadata metadata, boolean refresh) {
    @Override public String toString() {
        return "SystemSessionEstablishedEvent[sessionId=" + sessionId + ", userId=" + userId + ", refresh=" + refresh + "]";
    }
}
