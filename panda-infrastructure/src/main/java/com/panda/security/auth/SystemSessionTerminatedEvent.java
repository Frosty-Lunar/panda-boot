package com.panda.security.auth;

/** Terminal snapshot for observers; fingerprints are already hashed and must not be hashed twice. */
public record SystemSessionTerminatedEvent(SystemSessionStore.SessionRecord session, String reason) {}
