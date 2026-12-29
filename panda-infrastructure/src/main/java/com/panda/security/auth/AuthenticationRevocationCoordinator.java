package com.panda.security.auth;

import com.panda.common.namespace.ProductNamespace;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * 会话撤销/账号版本推进的本地关闭及跨节点加速通知。
 * Redis PubSub 丢失、重投或不可用均不改变认证权威；WS 仍逐帧、逐推送及定时严格复检。
 */
@Component
@Slf4j
public class AuthenticationRevocationCoordinator {

    private static final String REVOCATION_CHANNEL_SUFFIX = ":AUTH:REVOCATION";
    private static final Pattern SESSION_ID_PATTERN = Pattern.compile("[1-9][0-9]*\\.[0-9a-f]{32}");
    private static final Pattern NAMESPACE_PATTERN = Pattern.compile("[a-zA-Z0-9:_,.\\-]{1,200}");

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectProvider<AuthenticatedConnectionRegistry> connectionRegistries;
    private final String namespace;

    public AuthenticationRevocationCoordinator(StringRedisTemplate stringRedisTemplate,
                                               ObjectProvider<AuthenticatedConnectionRegistry> connectionRegistries,
                                               Environment environment) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.connectionRegistries = connectionRegistries;
        String[] profiles = environment.getActiveProfiles();
        if (profiles.length == 0) {
            profiles = environment.getDefaultProfiles();
        }
        String defaultNamespace = environment.getProperty("spring.application.name", "panda") + ":"
                + String.join(",", Arrays.stream(profiles).sorted().toList());
        String namespace = environment.getProperty("panda.auth.revocation.namespace", defaultNamespace);
        if (!NAMESPACE_PATTERN.matcher(namespace).matches()) {
            throw new IllegalArgumentException("panda.auth.revocation.namespace must be 1-200 safe application/profile characters");
        }
        this.namespace = namespace;
    }

    /**
     * 通道前缀由产品命名空间实时派生，保证与按调用时计算前缀的缓存/状态域在进程内保持一致。
     */
    public String getRevocationChannel() {
        return ProductNamespace.current() + REVOCATION_CHANNEL_SUFFIX + ":" + namespace;
    }

    @EventListener
    public void onSessionRevoked(SystemSessionRevokedEvent event) {
        publishSessionRevoked(event.sessionId());
    }

    /** Account writes are authoritative only after commit; rolled-back writes must not close connections. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAccountAuthenticationChanged(SystemAccountAuthenticationChangedEvent event) {
        publishAccountVersionChanged(event.userId(), event.authVersion());
    }

    /** Caller must revoke the authoritative session first; this method only closes/notifies connections. */
    public void publishSessionRevoked(String sessionId) {
        if (!isSessionId(sessionId)) {
            return;
        }
        closeLocalSession(sessionId);
        publish("S|" + sessionId);
    }

    /** Caller must commit the new authoritative account version before invoking this hook. */
    public void publishAccountVersionChanged(long userId, long authVersion) {
        if (userId <= 0 || authVersion < 0) {
            return;
        }
        closeLocalAccountVersion(userId, authVersion);
        publish("A|" + userId + "|" + authVersion);
    }

    public void handleMessage(String payload) {
        if (payload == null || payload.length() > 256) {
            return;
        }
        String[] parts = payload.split("\\|", -1);
        if (parts.length == 2 && "S".equals(parts[0]) && isSessionId(parts[1])) {
            closeLocalSession(parts[1]);
        } else if (parts.length == 3 && "A".equals(parts[0])) {
            try {
                long userId = Long.parseLong(parts[1]);
                long authVersion = Long.parseLong(parts[2]);
                if (userId > 0 && authVersion >= 0) {
                    closeLocalAccountVersion(userId, authVersion);
                }
            } catch (NumberFormatException ignored) {
                // Invalid, old token-fingerprint or unknown wire formats are never authorization input.
            }
        }
    }

    private static boolean isSessionId(String sessionId) {
        if (sessionId == null || !SESSION_ID_PATTERN.matcher(sessionId).matches()) {
            return false;
        }
        try {
            return Long.parseLong(sessionId.substring(0, sessionId.indexOf('.'))) > 0;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private void publish(String payload) {
        try {
            stringRedisTemplate.convertAndSend(getRevocationChannel(), payload);
        } catch (Exception exception) {
            log.warn("认证撤销加速通知失败；连接仍由权威复检保护", exception);
        }
    }

    private void closeLocalSession(String sessionId) {
        closeLocal(registry -> registry.closeBySessionId(sessionId));
    }

    private void closeLocalAccountVersion(long userId, long authVersion) {
        closeLocal(registry -> registry.closeByAccountVersion(userId, authVersion));
    }

    private void closeLocal(java.util.function.Consumer<AuthenticatedConnectionRegistry> action) {
        try {
            connectionRegistries.orderedStream().forEach(registry -> {
                try {
                    action.accept(registry);
                } catch (Exception exception) {
                    log.warn("关闭已撤销认证连接失败: registry={}", registry.getClass().getName(), exception);
                }
            });
        } catch (Exception exception) {
            log.warn("读取认证连接注册表失败；连接仍由权威复检保护", exception);
        }
    }
}
