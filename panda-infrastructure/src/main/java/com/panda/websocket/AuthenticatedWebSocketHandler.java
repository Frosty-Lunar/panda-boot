package com.panda.websocket;

import cn.hutool.core.util.StrUtil;
import com.panda.security.auth.AuthenticatedConnectionRegistry;
import com.panda.security.auth.SystemSessionManager;
import com.panda.security.auth.SystemSessionManager.SessionIdentity;
import com.panda.security.auth.WebSocketAuthenticationLimits;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * 系统会话首帧认证、稳定 SID 绑定及长连接生命周期。
 * 所有业务帧（包括文本 ping）和出站帧均重新校验系统会话及数据库账号版本；
 * 定时校验覆盖无入站/无推送连接，PubSub 仅加速撤销，不是认证依据。
 */
@Slf4j
public abstract class AuthenticatedWebSocketHandler extends TextWebSocketHandler
        implements AuthenticatedConnectionRegistry {

    private static final long AUTHENTICATION_TIMEOUT_SECONDS = 10L;
    private static final Duration IDLE_TIMEOUT = Duration.ofMinutes(5);
    private static final Duration IDLE_SWEEP_INTERVAL = Duration.ofSeconds(60);
    private static final Duration VERIFICATION_INTERVAL = Duration.ofSeconds(5);
    protected static final int SEND_TIME_LIMIT_MS = 10_000;
    protected static final int SEND_BUFFER_SIZE_LIMIT_BYTES = 512 * 1024;

    /** Pending and authenticated states share one map, so closing cannot be undone by late AUTH. */
    private final Map<String, Connection> connections = new ConcurrentHashMap<>();
    private final Map<String, ScheduledFuture<?>> authenticationTimeouts = new ConcurrentHashMap<>();
    private final Map<String, Long> lastActiveAt = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler;
    private final SystemSessionManager sessionManager;

    protected AuthenticatedWebSocketHandler(String schedulerName, SystemSessionManager sessionManager) {
        this.sessionManager = sessionManager;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(
                Thread.ofVirtual().name(schedulerName, 0).factory());
        scheduler.scheduleWithFixedDelay(this::verifyAuthenticatedSessions,
                VERIFICATION_INTERVAL.toSeconds(), VERIFICATION_INTERVAL.toSeconds(), TimeUnit.SECONDS);
        scheduler.scheduleWithFixedDelay(this::reclaimIdleSessions,
                IDLE_SWEEP_INTERVAL.toSeconds(), IDLE_SWEEP_INTERVAL.toSeconds(), TimeUnit.SECONDS);
    }

    protected abstract String endpointName();

    protected abstract void authenticate(WebSocketSession session, String payload);

    protected abstract void handleAuthenticatedMessage(WebSocketSession session, String payload);

    protected abstract void onSessionCleanup(String sessionId);

    protected abstract void onShutdown();

    /** Validate before publishing the binding, then validate again to close the registration/revoke race. */
    protected final SessionIdentity registerAuthenticatedSession(WebSocketSession session, String accessToken) {
        SessionIdentity identity;
        try {
            identity = sessionManager.requireActive(accessToken);
            if (identity == null) {
                rejectUnauthenticated(session, "认证失败");
                return null;
            }
        } catch (Exception ignored) {
            rejectUnauthenticated(session, "认证失败");
            return null;
        }
        Connection registered = new Connection(decorateSession(session), accessToken, identity);
        Connection result = connections.computeIfPresent(session.getId(), (id, previous) ->
                previous.identity() == null ? registered : previous);
        if (result != registered) {
            closeInvalidAuthenticatedSession(session);
            return null;
        }
        if (!validateAuthenticatedSession(session.getId())) {
            return null;
        }
        cancelAuthenticationTimeout(session.getId());
        touch(session.getId());
        return identity;
    }

    protected final boolean isAuthenticated(String sessionId) {
        return identityForSession(sessionId) != null;
    }

    protected final SessionIdentity identityForSession(String sessionId) {
        Connection connection = connections.get(sessionId);
        return connection == null ? null : connection.identity();
    }

    protected final List<String> authenticatedSessionIds() {
        return connections.entrySet().stream().filter(entry -> entry.getValue().identity() != null)
                .map(Map.Entry::getKey).toList();
    }

    protected final WebSocketSession sessionById(String sessionId) {
        Connection connection = connections.get(sessionId);
        return connection == null || connection.identity() == null ? null : connection.session();
    }

    protected final void touch(String sessionId) {
        connections.computeIfPresent(sessionId, (id, connection) -> {
            if (connection.identity() != null) {
                lastActiveAt.put(id, System.currentTimeMillis());
            }
            return connection;
        });
    }

    /** No positive cache: requireActive checks session/access expiry and authoritative account state. */
    protected final boolean validateAuthenticatedSession(String sessionId) {
        Connection connection = connections.get(sessionId);
        if (connection == null || connection.identity() == null) {
            return false;
        }
        try {
            if (connection.session().isOpen()
                    && connection.identity().equals(sessionManager.requireActive(connection.accessToken()))
                    && connections.get(sessionId) == connection) {
                return true;
            }
        } catch (Exception ignored) {
            // Redis or DB unavailable is not permission to retain an authenticated connection.
        }
        closeInvalidAuthenticatedSession(connection.session());
        return false;
    }

    protected final void sendMessage(WebSocketSession session, TextMessage message) {
        if (!validateAuthenticatedSession(session.getId())) {
            return;
        }
        WebSocketSession target = sessionById(session.getId());
        if (target == null) {
            return;
        }
        try {
            target.sendMessage(message);
        } catch (Exception exception) {
            cleanupSession(session.getId());
            log.warn("[{}] 发送失败，已清理会话 sessionId={}", endpointName(), session.getId(), exception);
            closeSession(target, CloseStatus.SERVER_ERROR);
        }
    }

    protected final WebSocketSession decorateSession(WebSocketSession session) {
        return new ConcurrentWebSocketSessionDecorator(
                session, SEND_TIME_LIMIT_MS, SEND_BUFFER_SIZE_LIMIT_BYTES);
    }

    protected final void closeSession(WebSocketSession session, CloseStatus status) {
        try {
            session.close(status);
        } catch (Exception exception) {
            log.debug("[{}] 关闭 WebSocket 失败 sessionId={}", endpointName(), session.getId(), exception);
        }
    }

    protected final void rejectUnauthenticated(WebSocketSession session, String reason) {
        cleanupSession(session.getId());
        log.warn("[{}] {} sessionId={}", endpointName(), reason, session.getId());
        closeSession(session, CloseStatus.NOT_ACCEPTABLE);
    }

    protected final void closeInvalidAuthenticatedSession(WebSocketSession session) {
        cleanupSession(session.getId());
        closeSession(session, CloseStatus.POLICY_VIOLATION);
    }

    /** Package visibility lets direct tests advance authority without sleeping. */
    void verifyAuthenticatedSessions() {
        authenticatedSessionIds().forEach(this::validateAuthenticatedSession);
    }

    void reclaimIdleSessions() {
        long deadline = System.currentTimeMillis() - IDLE_TIMEOUT.toMillis();
        authenticatedSessionIds().forEach(sessionId -> {
            Long activeAt = lastActiveAt.get(sessionId);
            if (activeAt != null && activeAt >= deadline) {
                return;
            }
            WebSocketSession session = sessionById(sessionId);
            if (session != null) {
                cleanupSession(sessionId);
                closeSession(session, CloseStatus.GOING_AWAY);
            }
        });
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        connections.put(session.getId(), new Connection(session, null, null));
        scheduleAuthenticationTimeout(session);
        log.debug("[{}] 等待认证 sessionId={}", endpointName(), session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String sessionId = session.getId();
        if (!isAuthenticated(sessionId)) {
            if (!connections.containsKey(sessionId)
                    || message.getPayloadLength() > WebSocketAuthenticationLimits.MAX_INBOUND_MESSAGE_BYTES) {
                rejectUnauthenticated(session, "认证连接已关闭或消息过长");
                return;
            }
            authenticate(session, message.getPayload());
            return;
        }
        if (!validateAuthenticatedSession(sessionId)) {
            return;
        }
        touch(sessionId);
        if (StrUtil.equalsIgnoreCase(message.getPayload(), "ping")) {
            sendMessage(session, new TextMessage("pong"));
            return;
        }
        handleAuthenticatedMessage(session, message.getPayload());
    }

    @Override
    protected void handlePongMessage(WebSocketSession session, PongMessage message) {
        if (!isAuthenticated(session.getId())) {
            rejectUnauthenticated(session, "首帧不是认证消息");
        } else if (validateAuthenticatedSession(session.getId())) {
            touch(session.getId());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        cleanupSession(session.getId());
        log.debug("[{}] 连接关闭 sessionId={}, status={}", endpointName(), session.getId(), status);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        cleanupSession(session.getId());
        closeSession(session, CloseStatus.SERVER_ERROR);
        log.warn("[{}] 传输错误 sessionId={}", endpointName(), session.getId(), exception);
    }

    @Override
    public final void closeBySessionId(String sessionId) {
        if (StrUtil.isBlank(sessionId)) {
            return;
        }
        connections.forEach((socketId, connection) -> {
            if (connection.identity() != null && sessionId.equals(connection.identity().sessionId())) {
                closeInvalidAuthenticatedSession(connection.session());
            }
        });
    }

    @Override
    public final void closeByAccountVersion(long userId, long authVersion) {
        connections.forEach((socketId, connection) -> {
            SessionIdentity identity = connection.identity();
            if (identity != null && identity.userId() == userId && identity.authVersion() < authVersion) {
                closeInvalidAuthenticatedSession(connection.session());
            }
        });
    }

    private void scheduleAuthenticationTimeout(WebSocketSession session) {
        ScheduledFuture<?> timeout = scheduler.schedule(() -> {
            if (!isAuthenticated(session.getId())) {
                rejectUnauthenticated(session, "认证超时");
            }
        }, AUTHENTICATION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        ScheduledFuture<?> previous = authenticationTimeouts.put(session.getId(), timeout);
        if (previous != null) {
            previous.cancel(false);
        }
    }

    private void cancelAuthenticationTimeout(String sessionId) {
        ScheduledFuture<?> timeout = authenticationTimeouts.remove(sessionId);
        if (timeout != null) {
            timeout.cancel(false);
        }
    }

    protected final boolean cleanupSession(String sessionId) {
        Connection removed = connections.remove(sessionId);
        cancelAuthenticationTimeout(sessionId);
        lastActiveAt.remove(sessionId);
        try {
            onSessionCleanup(sessionId);
        } catch (Exception exception) {
            log.warn("[{}] 清理连接业务状态失败 sessionId={}", endpointName(), sessionId, exception);
        }
        return removed != null && removed.identity() != null;
    }

    @PreDestroy
    public void destroy() {
        scheduler.shutdownNow();
        authenticationTimeouts.values().forEach(timeout -> timeout.cancel(false));
        authenticationTimeouts.clear();
        connections.values().forEach(connection -> closeSession(connection.session(), CloseStatus.GOING_AWAY));
        connections.keySet().forEach(this::cleanupSession);
        onShutdown();
    }

    private record Connection(WebSocketSession session, String accessToken, SessionIdentity identity) {
    }
}
