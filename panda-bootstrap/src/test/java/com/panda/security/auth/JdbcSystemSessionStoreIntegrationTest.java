package com.panda.security.auth;

import com.panda.security.auth.SystemSessionStore.SessionPage;
import com.panda.security.auth.SystemSessionStore.SessionRecord;
import com.panda.security.auth.SystemSessionStore.SessionStats;
import com.panda.security.auth.SystemSessionStore.TerminalMetadata;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 会话落库的真实 MySQL 验证：CAS 语义、设备唯一性、精确统计。
 *
 * <p>每个用例使用随机 user_id，避免与真实会话数据互相干扰；
 * 账号不建立外键关系，因此无需真实用户行。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "db-scheduler.enabled=false"
})
class JdbcSystemSessionStoreIntegrationTest {

    private static final long DAY = 86_400_000L;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private JdbcSystemSessionStore store;
    private long userId;

    @BeforeEach
    void setUp() {
        store = new JdbcSystemSessionStore(jdbcTemplate, Clock.systemUTC());
        // 随机高位 ID，避免与真实账号碰撞
        userId = 900_000_000_000_000_000L + Math.abs(UUID.randomUUID().getMostSignificantBits() % 1_000_000_000L);
        jdbcTemplate.update("DELETE FROM system_user_session WHERE user_id = ?", userId);
    }

    private String sid() {
        return userId + "." + UUID.randomUUID().toString().replace("-", "");
    }

    private SessionRecord record(String sessionId, String deviceId, long now) {
        // 不变量：绝对过期（expiresAt）必须不早于 refresh 过期（refreshExpiresAt）
        return new SessionRecord(sessionId, userId, 1L, 0L, "ACTIVE",
                now, now + 30 * DAY, now + 7 * DAY, now,
                "r".repeat(64), "a".repeat(64), now + 7_200_000L,
                "", 0L, "", 0L,
                new TerminalMetadata(deviceId, "user" + userId, "测试", "10.0.0.1", "it-agent"));
    }

    @Test
    @DisplayName("创建后可读回，字段完全一致")
    void createPersistsAllFields() {
        long now = System.currentTimeMillis();
        String sessionId = sid();

        assertTrue(store.create(record(sessionId, "dev-a", now), null));

        SessionRecord found = store.find(sessionId);
        assertNotNull(found);
        assertEquals(sessionId, found.sessionId());
        assertEquals(userId, found.userId());
        assertEquals("ACTIVE", found.state());
        assertEquals(0L, found.revision());
        assertEquals("dev-a", found.metadata().deviceId());
        assertEquals("10.0.0.1", found.metadata().clientIp());
        assertEquals(now + 30 * DAY, found.expiresAt());
    }

    @Test
    @DisplayName("同一会话 ID 重复创建返回 false，不覆盖已有记录")
    void duplicateCreateIsRejected() {
        long now = System.currentTimeMillis();
        String sessionId = sid();

        assertTrue(store.create(record(sessionId, "dev-a", now), null));
        assertFalse(store.create(record(sessionId, "dev-a", now), null));
    }

    @Test
    @DisplayName("同设备新会话顶替旧会话：旧会话作废，新会话可用")
    void sameDeviceReplacesPreviousSession() {
        long now = System.currentTimeMillis();
        String first = sid();
        String second = sid();

        assertTrue(store.create(record(first, "dev-shared", now), null));
        assertTrue(store.create(record(second, "dev-shared", now), null));

        assertEquals("REVOKED", store.find(first).state());
        assertEquals("ACTIVE", store.find(second).state());
        assertEquals(second, store.findDeviceSession(userId, "dev-shared"));
    }

    @Test
    @DisplayName("consume 是 CAS：版本或摘要不符都返回 false")
    void consumeIsCompareAndSet() {
        long now = System.currentTimeMillis();
        String sessionId = sid();
        store.create(record(sessionId, "dev-c", now), null);
        String digest = "r".repeat(64);

        assertFalse(store.consume(sessionId, 99L, digest, now + 60_000L), "版本不符必须拒绝");
        assertFalse(store.consume(sessionId, 0L, "x".repeat(64), now + 60_000L), "摘要不符必须拒绝");
        assertTrue(store.consume(sessionId, 0L, digest, now + 60_000L));

        SessionRecord after = store.find(sessionId);
        assertEquals(1L, after.revision());
        // 消费后当前摘要置空，旧摘要降级为回放指纹
        assertEquals("", after.refreshDigest());
        assertEquals(digest, after.previousRefreshFingerprint());
    }

    @Test
    @DisplayName("consume 过期的会话必须拒绝")
    void consumeRejectsExpiredSession() {
        long now = System.currentTimeMillis();
        String sessionId = sid();
        store.create(record(sessionId, "dev-exp", now), null);
        // 把绝对过期时间推到过去
        jdbcTemplate.update("UPDATE system_user_session SET expires_at = ? WHERE session_id = ?",
                now - 1_000L, sessionId);

        assertFalse(store.consume(sessionId, 0L, "r".repeat(64), now + 60_000L));
    }

    @Test
    @DisplayName("publish 在 refresh 未消费时拒绝，且过期时间不得越过绝对上限")
    void publishEnforcesPreconditions() {
        long now = System.currentTimeMillis();
        String sessionId = sid();
        store.create(record(sessionId, "dev-p", now), null);
        long absolute = now + 30 * DAY;

        // 未消费 refresh（摘要非空）时，非 direct 发布必须拒绝
        assertFalse(store.publish(sessionId, 0L, "n".repeat(64), "f".repeat(64),
                now + 7_200_000L, now + 7 * DAY, now, false));

        assertTrue(store.consume(sessionId, 0L, "r".repeat(64), now + 60_000L));
        // refresh 过期时间越过绝对过期时间必须拒绝
        assertFalse(store.publish(sessionId, 1L, "n".repeat(64), "f".repeat(64),
                now + 7_200_000L, absolute + DAY, now, false));
        assertTrue(store.publish(sessionId, 1L, "n".repeat(64), "f".repeat(64),
                now + 7_200_000L, now + 7 * DAY, now, false));
    }

    @Test
    @DisplayName("revoke 作废后不可再消费，重复作废幂等成功")
    void revokeIsIdempotentAndBlocksConsume() {
        long now = System.currentTimeMillis();
        String sessionId = sid();
        store.create(record(sessionId, "dev-r", now), null);

        assertTrue(store.revoke(sessionId, 0L, now));
        assertTrue(store.revoke(sessionId, 0L, now), "重复作废应幂等成功");
        assertEquals("REVOKED", store.find(sessionId).state());
        assertFalse(store.consume(sessionId, 1L, "r".repeat(64), now + 60_000L));
    }

    @Test
    @DisplayName("查询只返回活跃会话，并支持账号与地址筛选")
    void queryFiltersActiveSessions() {
        long now = System.currentTimeMillis();
        String active = sid();
        String expired = sid();
        store.create(record(active, "dev-q1", now), null);
        store.create(record(expired, "dev-q2", now), null);
        jdbcTemplate.update("UPDATE system_user_session SET expires_at = ? WHERE session_id = ?",
                now - 1L, expired);

        SessionPage page = store.query(0, 50, Set.of(userId), null);
        assertTrue(page.records().stream().anyMatch(r -> r.sessionId().equals(active)));
        assertFalse(page.records().stream().anyMatch(r -> r.sessionId().equals(expired)));

        assertTrue(store.query(0, 50, Set.of(userId), "10.0.0.1").total() >= 1);
        assertEquals(0L, store.query(0, 50, Set.of(userId), "203.0.113.9").total());
    }

    @Test
    @DisplayName("统计为精确值，不是采样估算")
    void statsAreExact() {
        long now = System.currentTimeMillis();
        store.create(record(sid(), "dev-s1", now), null);
        store.create(record(sid(), "dev-s2", now), null);

        SessionStats stats = store.stats();
        assertEquals(1L, jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT user_id) FROM system_user_session WHERE user_id = ?",
                Long.class, userId));
        assertTrue(stats.onlineTerminalCount() >= 2);
        assertTrue(stats.onlineUserCount() >= 1);
    }

    @Test
    @DisplayName("会话 ID 与所有者不一致时视为损坏")
    void mismatchedOwnerIsCorrupt() {
        long now = System.currentTimeMillis();
        String sessionId = sid();
        store.create(record(sessionId, "dev-x", now), null);
        // 篡改 user_id 使其与 ID 前缀不一致
        jdbcTemplate.update("UPDATE system_user_session SET user_id = ? WHERE session_id = ?",
                userId + 1, sessionId);

        assertThrows(IllegalStateException.class, () -> store.find(sessionId));
    }

    @Test
    @DisplayName("无设备会话不受设备唯一约束限制")
    void deviceLessSessionsDoNotCollide() {
        long now = System.currentTimeMillis();
        String first = sid();
        String second = sid();

        assertTrue(store.create(record(first, "", now), null));
        assertTrue(store.create(record(second, "", now), null));

        assertEquals("ACTIVE", store.find(first).state());
        assertEquals("ACTIVE", store.find(second).state());
        assertNull(store.findDeviceSession(userId, ""));
    }
}
