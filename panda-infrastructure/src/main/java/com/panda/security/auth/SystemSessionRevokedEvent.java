package com.panda.security.auth;

/** Emitted only after authoritative terminal state has committed. Contains no credentials. */
public record SystemSessionRevokedEvent(String sessionId) {}
