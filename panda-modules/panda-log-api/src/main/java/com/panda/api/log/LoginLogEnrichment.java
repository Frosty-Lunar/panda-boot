package com.panda.api.log;

/** Business-owned labels and session checks; implemented by the authentication/system domain. */
public interface LoginLogEnrichment {
    String labelOf(String typeCode, Object value);
    boolean isTokenOnline(Long userId, String tokenFingerprint);
}
