package com.panda.security.auth;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import com.panda.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static com.panda.security.auth.SystemSessionStore.*;

/** Session authority and two-phase refresh publication; Sa-Token alone never proves eligibility. */
@Component
@Slf4j
public class SystemSessionManager {
    public static final String TOKEN_SESSION_ID_KEY = "systemSessionId";
    public static final String TOKEN_AUTH_VERSION_KEY = "systemAuthVersion";
    public static final long ACCESS_TIMEOUT_SECONDS = 7200;
    public static final long REFRESH_TIMEOUT_SECONDS = Duration.ofDays(30).toSeconds();
    public static final long ABSOLUTE_TIMEOUT_SECONDS = Duration.ofDays(90).toSeconds();
    /** Grace window in which the just-rotated refresh credential may replay idempotently (multi-tab retries). */
    public static final long REFRESH_REPLAY_GRACE_MS = 60_000;
    private static final SecureRandom RANDOM = new SecureRandom();
    private final SystemSessionStore store;
    private final SystemSessionAccountValidator validator;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final Supplier<StpLogic> logic;

    public record SessionIdentity(String sessionId, long userId, long authVersion) {}
    public record IssuedTokens(String sessionId, long userId, long authVersion, String accessToken,
                               long expiresTime, String refreshToken) {
        @Override public String toString() {
            return "IssuedTokens[sessionId=" + sessionId + ", userId=" + userId + ", authVersion=" + authVersion + "]";
        }
    }

    @Autowired
    public SystemSessionManager(SystemSessionStore store, SystemSessionAccountValidator validator,
                                ApplicationEventPublisher events) {
        this(store, validator, events, Clock.systemUTC(), StpSystem::getStpLogic);
    }

    public SystemSessionManager(SystemSessionStore store, SystemSessionAccountValidator validator,
                                ApplicationEventPublisher events, Clock clock, Supplier<StpLogic> logic) {
        this.store = Objects.requireNonNull(store);
        this.validator = Objects.requireNonNull(validator);
        this.events = Objects.requireNonNull(events);
        this.clock = Objects.requireNonNull(clock);
        this.logic = Objects.requireNonNull(logic);
    }

    public IssuedTokens open(long userId, long authVersion, TerminalMetadata metadata) {
        if (userId <= 0 || authVersion < 0) throw expired();
        Objects.requireNonNull(metadata, "metadata");
        validator.validate(userId, authVersion);
        long now = clock.millis();
        String sid = userId + "." + UUID.randomUUID().toString().replace("-", "");
        long absolute = now + Duration.ofSeconds(ABSOLUTE_TIMEOUT_SECONDS).toMillis();
        String refresh = newRefresh(sid);
        String access = null;
        boolean committed = false;
        try {
            access = prepareAccess(sid, userId, authVersion, metadata, ACCESS_TIMEOUT_SECONDS);
            long accessExpiry = accessExpiry(access, absolute);
            SessionRecord record = new SessionRecord(sid, userId, authVersion, 0, "ACTIVE", now, absolute,
                    Math.min(absolute, now + REFRESH_TIMEOUT_SECONDS * 1000), now, digest(refresh),
                    digest(access), accessExpiry, "", 0, "", 0, metadata);
            for (int attempt = 0; attempt < 8; attempt++) {
                String oldSid = store.findDeviceSession(userId, metadata.deviceId());
                validator.validate(userId, authVersion);
                if (store.create(record, oldSid)) {
                    committed = true;
                    if (oldSid != null) {
                        notifyObservers(new SystemSessionRevokedEvent(oldSid));
                        SessionRecord replaced = store.find(oldSid);
                        if (replaced != null) notifyObservers(new SystemSessionTerminatedEvent(replaced, "REPLACED"));
                    }
                    break;
                }
            }
            if (!committed) throw new IllegalStateException("Concurrent session creation did not converge");
            // Security-changing transactions may have committed while token/Redis writes were in flight.
            validator.validate(userId, authVersion);
            requireActive(access);
            notifyObservers(new SystemSessionEstablishedEvent(sid, userId, access, authVersion, metadata, false));
            return new IssuedTokens(sid, userId, authVersion, access, remainingSeconds(accessExpiry), refresh);
        } catch (RuntimeException exception) {
            if (committed) suppressRevoke(sid, exception);
            cleanupAccess(access, exception);
            throw exception;
        }
    }

    public IssuedTokens rotate(String refreshToken, String deviceId) {
        String sid = refreshSessionId(refreshToken);
        SessionRecord current = store.find(sid);
        long now = clock.millis();
        if (current == null || !current.active(now) || current.refreshExpiresAt() <= now) throw expired();
        // A supplied device cannot rebind a stolen refresh credential to another browser.
        if (deviceId != null && !deviceId.isBlank() && !deviceId.equals(current.metadata().deviceId())) throw expired();
        validator.validate(current.userId(), current.authVersion());
        String presented = digest(refreshToken);
        // A second tab retrying the credential that was just rotated presents the previous
        // fingerprint; inside the grace window that is an idempotent replay, not a replay attack.
        boolean replayInGrace = !presented.equals(current.refreshDigest())
                && presented.equals(current.previousRefreshFingerprint())
                && current.previousRefreshValidUntil() >= now;
        if (!replayInGrace) {
            if (!presented.equals(current.refreshDigest())) throw expired();
            if (!store.consume(sid, current.revision(), presented, now + REFRESH_REPLAY_GRACE_MS)) throw expired();
        }
        String access = null;
        try {
            validator.validate(current.userId(), current.authVersion());
            long ttl = Math.min(ACCESS_TIMEOUT_SECONDS, (current.expiresAt() - clock.millis()) / 1000);
            if (ttl <= 0) throw expired();
            access = prepareAccess(sid, current.userId(), current.authVersion(), current.metadata(), ttl);
            String refresh = newRefresh(sid);
            long accessExpiry = accessExpiry(access, current.expiresAt());
            long refreshExpiry = Math.min(current.expiresAt(), clock.millis() + REFRESH_TIMEOUT_SECONDS * 1000);
            validator.validate(current.userId(), current.authVersion());
            // Publication is impossible if revoke/replacement changed state/revision after consumption.
            long publishRevision = replayInGrace ? current.revision() : current.revision() + 1;
            if (!store.publish(sid, publishRevision, digest(refresh), digest(access),
                    accessExpiry, refreshExpiry, clock.millis(), replayInGrace)) throw expired();
            validator.validate(current.userId(), current.authVersion());
            requireActive(access);
            notifyObservers(new SystemSessionEstablishedEvent(sid, current.userId(), access,
                    current.authVersion(), current.metadata(), true));
            return new IssuedTokens(sid, current.userId(), current.authVersion(), access,
                    remainingSeconds(accessExpiry), refresh);
        } catch (RuntimeException exception) {
            suppressRevoke(sid, exception);
            cleanupAccess(access, exception);
            throw exception;
        }
    }

    public SessionIdentity requireActive(String accessToken) {
        if (accessToken == null || accessToken.isBlank() || accessToken.length() > 1024) throw expired();
        StpLogic stp = logic.get();
        Object owner = stp.getLoginIdByToken(accessToken);
        if (owner == null || stp.getTokenTimeout(accessToken) <= 0) throw expired();
        stp.checkActiveTimeout(accessToken);
        SaSession tokenSession = stp.getTokenSessionByToken(accessToken, false);
        Object boundSid = tokenSession == null ? null : tokenSession.get(TOKEN_SESSION_ID_KEY);
        Object boundVersion = tokenSession == null ? null : tokenSession.get(TOKEN_AUTH_VERSION_KEY);
        if (!(boundSid instanceof String sid) || !(boundVersion instanceof Number version)) throw expired();
        long userId;
        try {
            userId = SystemSessionStore.owner(sid);
        } catch (IllegalArgumentException exception) {
            throw expired();
        }
        if (!String.valueOf(userId).equals(String.valueOf(owner))) throw expired();
        SessionRecord record = store.find(sid);
        checkAccess(record, digest(accessToken), version.longValue(), clock.millis());
        validator.validate(userId, record.authVersion());
        // Do not return a positive result from state read before a potentially slow DB validation.
        record = store.find(sid);
        checkAccess(record, digest(accessToken), version.longValue(), clock.millis());
        return new SessionIdentity(sid, userId, record.authVersion());
    }

    private void checkAccess(SessionRecord record, String fingerprint, long version, long now) {
        if (record == null || !record.active(now) || record.authVersion() != version) throw expired();
        boolean current = fingerprint.equals(record.accessFingerprint()) && record.accessExpiresAt() > now;
        boolean previous = fingerprint.equals(record.previousAccessFingerprint()) && record.previousAccessExpiresAt() > now;
        if (!current && !previous) throw expired();
    }

    public SessionRecord getSession(String sessionId) { return store.find(sessionId); }
    public SessionPage querySessions(int offset, int limit) { return querySessions(offset, limit, null, null); }

    public SessionPage querySessions(int offset, int limit, Set<Long> userIds, String clientIp) {
        SessionPage page = store.query(offset, limit, userIds, clientIp);
        List<SessionRecord> eligible = new ArrayList<>();
        for (SessionRecord candidate : page.records()) {
            eligibleIfActive(candidate, eligible);
        }
        return new SessionPage(List.copyOf(eligible), page.total(), page.nextOffset(), page.hasMore(),
                page.sampledAt());
    }

    /**
     * Candidate becomes an online session only if the account is still valid and the reloaded
     * authoritative record agrees with the sampled one. Account invalidation is absence;
     * infrastructure failures remain unavailable and must not be swallowed.
     */
    private void eligibleIfActive(SessionRecord candidate, List<SessionRecord> eligible) {
        try {
            validator.validate(candidate.userId(), candidate.authVersion());
        } catch (BusinessException ineligible) {
            if (!Integer.valueOf(401).equals(ineligible.getCode())) throw ineligible;
            return;
        } catch (NotLoginException ignored) {
            return;
        }
        var current = store.find(candidate.sessionId());
        var now = clock.millis();
        if (current != null && current.active(now) && current.authVersion() == candidate.authVersion()
                && (current.refreshExpiresAt() > now || current.accessExpiresAt() > now)) {
            eligible.add(current);
        }
    }

    /**
     * 在线统计委托给存储层的精确计数。
     *
     * <p>会话已落库，主数据即索引，无需再「最多采样 1000 条」做近似估算。</p>
     */
    public SessionStats getStats() {
        return store.stats();
    }

    public boolean revokeSession(String sessionId) {
        // A consumed refresh increments revision; retry rather than letting it escape a stale revoke CAS.
        for (int attempt = 0; attempt < 16; attempt++) {
            SessionRecord record = store.find(sessionId);
            if (record == null) return false;
            if ("REVOKED".equals(record.state())) {
                notifyObservers(new SystemSessionRevokedEvent(sessionId));
                return true;
            }
            if (store.revoke(sessionId, record.revision(), clock.millis())) {
                notifyObservers(new SystemSessionRevokedEvent(sessionId));
                notifyObservers(new SystemSessionTerminatedEvent(record, "REVOKED"));
                return true;
            }
        }
        throw new IllegalStateException("Concurrent session revocation did not converge");
    }

    /** Does not require the access generation to be current: a grace token still revokes its whole SID. */
    public boolean revokeAccessSession(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) return false;
        SaSession tokenSession = logic.get().getTokenSessionByToken(accessToken, false);
        Object sid = tokenSession == null ? null : tokenSession.get(TOKEN_SESSION_ID_KEY);
        return sid instanceof String value && revokeSession(value);
    }

    public static String refreshSessionId(String token) {
        if (token == null || token.length() > 128) throw expired();
        int separator = token.lastIndexOf('.');
        if (separator <= 0 || !token.substring(separator + 1).matches("[A-Za-z0-9_-]{43}")) throw expired();
        String sid = token.substring(0, separator);
        try { SystemSessionStore.owner(sid); }
        catch (IllegalArgumentException exception) { throw expired(); }
        return sid;
    }

    private String prepareAccess(String sid, long userId, long version, TerminalMetadata metadata, long ttl) {
        SaLoginParameter parameter = new SaLoginParameter().setDeviceType(sid).setIsConcurrent(true)
                .setIsShare(false).setTimeout(ttl)
                .setTerminalExtra("sessionId", sid).setTerminalExtra("username", safe(metadata.username()))
                .setTerminalExtra("realName", safe(metadata.realName())).setTerminalExtra("clientIp", safe(metadata.clientIp()))
                .setTerminalExtra("userAgent", safe(metadata.userAgent()));
        String access = logic.get().createLoginSession(userId, parameter);
        try {
            SaSession tokenSession = logic.get().getTokenSessionByToken(access);
            tokenSession.set(TOKEN_SESSION_ID_KEY, sid).set(TOKEN_AUTH_VERSION_KEY, version);
            return access;
        } catch (RuntimeException exception) {
            cleanupAccess(access, exception);
            throw exception;
        }
    }

    private long accessExpiry(String token, long absolute) {
        long timeout = logic.get().getTokenTimeout(token);
        if (timeout <= 0) throw expired();
        // Redis/Sa timeouts are rounded to seconds. Never extend the actual Sa-Token TTL.
        return Math.min(absolute, clock.millis() + timeout * 1000);
    }
    private long remainingSeconds(long expiry) { return Math.max(0, (expiry - clock.millis()) / 1000); }
    private static String newRefresh(String sid) {
        byte[] secret = new byte[32]; RANDOM.nextBytes(secret);
        return sid + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
    }
    private static String digest(String value) { return TokenFingerprint.sha256(value); }
    private static String safe(String value) { return value == null ? "" : value; }
    private void suppressRevoke(String sid, RuntimeException failure) {
        try { revokeSession(sid); } catch (RuntimeException revokeFailure) { failure.addSuppressed(revokeFailure); }
    }
    private void cleanupAccess(String access, RuntimeException failure) {
        if (access == null) return;
        try { logic.get().logoutByTokenValue(access); }
        catch (RuntimeException cleanupFailure) { failure.addSuppressed(cleanupFailure); }
    }
    private void notifyObservers(Object event) {
        try { events.publishEvent(event); }
        catch (RuntimeException failure) {
            // Audit/broadcast are observations, never the authoritative success condition.
            log.warn("Session observer failed: eventType={}", event.getClass().getSimpleName(), failure);
        }
    }
    private static NotLoginException expired() {
        return new NotLoginException("登录状态已过期，请重新登录", StpSystem.LOGIN_TYPE, NotLoginException.INVALID_TOKEN);
    }
}
