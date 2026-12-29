package com.panda.config.websocket;

import com.panda.system.interfaces.websocket.push.MonitorWebSocketHandler;
import com.panda.system.interfaces.websocket.push.NotificationWebSocketHandler;
import com.panda.security.auth.WebSocketAuthenticationLimits;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistration;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

import java.util.Arrays;

/**
 * WebSocket 配置类
 * 注册监控数据推送端点、通知推送端点
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final MonitorWebSocketHandler monitorWebSocketHandler;
    private final NotificationWebSocketHandler notificationWebSocketHandler;
    private final String allowedOrigins;

    public WebSocketConfig(
            MonitorWebSocketHandler monitorWebSocketHandler,
            NotificationWebSocketHandler notificationWebSocketHandler,
            @Value("${panda.cors.allowed-origins:}") String allowedOrigins
    ) {
        this.monitorWebSocketHandler = monitorWebSocketHandler;
        this.notificationWebSocketHandler = notificationWebSocketHandler;
        this.allowedOrigins = allowedOrigins;
    }

    @Bean
    public ServletServerContainerFactoryBean webSocketContainerFactory() {
        ServletServerContainerFactoryBean factory = new ServletServerContainerFactoryBean();
        factory.setMaxTextMessageBufferSize(WebSocketAuthenticationLimits.MAX_INBOUND_MESSAGE_BYTES);
        factory.setMaxBinaryMessageBufferSize(WebSocketAuthenticationLimits.MAX_INBOUND_MESSAGE_BYTES);
        return factory;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        configureAllowedOrigins(registry.addHandler(monitorWebSocketHandler, "/ws/monitor"));
        configureAllowedOrigins(registry.addHandler(notificationWebSocketHandler, "/ws/notification"));
    }

    void configureAllowedOrigins(WebSocketHandlerRegistration registration) {
        String[] origins = Arrays.stream((allowedOrigins == null ? "" : allowedOrigins).split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty() && !"*".equals(origin))
                .toArray(String[]::new);
        if (origins.length > 0) {
            registration.setAllowedOrigins(origins);
        }
    }
}
