package com.panda.security.auth;

/**
 * Inbound limits for the raw-token WebSocket authentication protocol.
 *
 * <p>Both socket endpoints require a compact first-frame {@code AUTH} JSON message.
 * Applying the same bound at the container and handler layers prevents a transport
 * buffer from accepting larger unauthenticated payloads than the protocol permits.</p>
 */
public final class WebSocketAuthenticationLimits {

    public static final int MAX_INBOUND_MESSAGE_BYTES = 4096;

    private WebSocketAuthenticationLimits() {
    }
}
