package com.panda.config.websocket;

import com.panda.config.websocket.WebSocketConfig;
import com.panda.security.auth.WebSocketAuthenticationLimits;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class WebSocketConfigTest {

    @Test
    void constrainsInboundWebSocketFramesToAuthenticationProtocolLimit() {
        ServletServerContainerFactoryBean factory = new WebSocketConfig(null, null, "*")
                .webSocketContainerFactory();

        assertEquals(WebSocketAuthenticationLimits.MAX_INBOUND_MESSAGE_BYTES,
                factory.getMaxTextMessageBufferSize());
        assertEquals(WebSocketAuthenticationLimits.MAX_INBOUND_MESSAGE_BYTES,
                factory.getMaxBinaryMessageBufferSize());
    }

    @Test
    void wildcardOriginDoesNotOpenWebSocketHandshakes() {
        WebSocketHandlerRegistration registration = mock(WebSocketHandlerRegistration.class);

        new WebSocketConfig(null, null, "*").configureAllowedOrigins(registration);

        verifyNoInteractions(registration);
    }

    @Test
    void trustedOriginsAreRegisteredExactly() {
        WebSocketHandlerRegistration registration = mock(WebSocketHandlerRegistration.class);

        new WebSocketConfig(null, null, "https://admin.example.test, https://app.example.test")
                .configureAllowedOrigins(registration);

        verify(registration).setAllowedOrigins("https://admin.example.test", "https://app.example.test");
    }
}
