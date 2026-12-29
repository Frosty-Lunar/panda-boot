package com.panda.security.auth;

import com.panda.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 权威会话状态的 MySQL 实现：会话跨重启存活，不再依赖 Redis。
 *
 * <h2>与原 Redis 实现的语义对应</h2>
 * 原实现用 15 段 Lua 脚本保证原子性，因为 Redis 没有事务可用。落库后大部分脚本
 * 可以直接映射为单条 SQL：
 * <ul>
 *   <li>{@code CREATE/CONSUME/PUBLISH/REVOKE} 的「读-判断-写」是 CAS，落库后是
 *       {@code UPDATE ... WHERE revision = ?}，影响行数为 0 与原脚本返回 0 等价。</li>
 *   <li>8 段 ZSET 投影索引与 6 段修复脚本整体删除：本表用索引列直接表达
 *       「在线 / 按账号 / 按地址」筛选，主数据与查询路径同源，不存在需要修复的分叉。</li>
 * </ul>
 *
 * <h2>为什么 create 需要两步</h2>
 * 原 Lua 同时做三件事：写入会话、更新设备指针、作废被顶替的旧会话。
 * 落库后 {@code UNIQUE(user_id, device_id)} 承担设备指针的唯一性，而原语义是
 * 「新会话顶替旧会话」而非「拒绝新会话」，所以先作废占用同设备的旧会话，再插入。
 */
@Slf4j
@Component
public class JdbcSystemSessionStore implements SystemSessionStore {

    public static final int MAX_QUERY_SIZE = 200;
    /** 按账号/地址筛选时的匹配条数上限；超出要求调用方缩小范围（与原实现 5000 保持一致）。 */
    public static final int MAX_FILTERED_ROWS = 5_000;

    private static final Pattern SID = Pattern.compile("[1-9][0-9]{0,18}\\.[0-9a-f]{32}");
    private static final String ACTIVE = "ACTIVE";
    private static final String REVOKED = "REVOKED";

    private static final String COLUMNS = """
            session_id, user_id, auth_version, revision, state, created_at, expires_at,
            refresh_expires_at, last_seen_at, refresh_digest, access_fingerprint,
            access_expires_at, previous_access_fingerprint, previous_access_expires_at,
            previous_refresh_fingerprint, previous_refresh_valid_until,
            device_id, username, real_name, client_ip, user_agent
            """;

    private static final String INSERT_SQL = """
            INSERT INTO system_user_session (
                session_id, user_id, auth_version, revision, state, created_at, expires_at,
                refresh_expires_at, last_seen_at, refresh_digest, access_fingerprint,
                access_expires_at, previous_access_fingerprint, previous_access_expires_at,
                previous_refresh_fingerprint, previous_refresh_valid_until,
                device_id, username, real_name, client_ip, user_agent
            ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """;

    /** 作废后 refresh 摘要必须置空：已作废的会话不得再被消费。 */
    private static final String REVOKE_SQL = """
            UPDATE system_user_session
               SET state = ?, refresh_digest = '', revision = revision + 1
             WHERE session_id = ?
            """;

    private static final RowMapper<SessionRecord> ROW_MAPPER = (rs, rowNum) -> map(rs);

    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    @Autowired
    public JdbcSystemSessionStore(JdbcTemplate jdbcTemplate) {
        this(jdbcTemplate, Clock.systemUTC());
    }

    public JdbcSystemSessionStore(JdbcTemplate jdbcTemplate, Clock clock) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public static long owner(String sessionId) {
        if (sessionId == null || !SID.matcher(sessionId).matches()) {
            throw new IllegalArgumentException("Invalid session ID");
        }
        long id = Long.parseLong(sessionId.substring(0, sessionId.indexOf('.')));
        if (id <= 0) {
            throw new IllegalArgumentException("Invalid session owner");
        }
        return id;
    }

    // ==================== 读 ====================

    @Override
    public SessionRecord find(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return null;
        }
        List<SessionRecord> rows = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM system_user_session WHERE session_id = ?",
                ROW_MAPPER, sessionId);
        if (rows.isEmpty()) {
            return null;
        }
        SessionRecord record = rows.get(0);
        // 与原实现一致：会话归属必须与 ID 前缀自洽，否则视为损坏而不是静默接受
        if (!sessionId.equals(record.sessionId()) || owner(sessionId) != record.userId()) {
            throw new CorruptSessionException("Session ownership mismatch");
        }
        return record;
    }

    @Override
    public String findDeviceSession(long userId, String deviceId) {
        if (deviceId == null || deviceId.isBlank()) {
            return null;
        }
        List<String> rows = jdbcTemplate.queryForList(
                "SELECT session_id FROM system_user_session WHERE user_id = ? AND device_id = ? AND state = ?",
                String.class, userId, deviceId, ACTIVE);
        if (rows.isEmpty()) {
            return null;
        }
        String sessionId = rows.get(0);
        if (owner(sessionId) != userId) {
            throw new IllegalStateException("Device ownership mismatch");
        }
        return sessionId;
    }

    // ==================== 写（CAS） ====================

    @Override
    public boolean create(SessionRecord record, String expectedDeviceSession) {
        long now = clock.millis();
        if (owner(record.sessionId()) != record.userId() || record.revision() != 0
                || !record.active(now) || record.refreshDigest().isBlank()
                || record.expiresAt() < record.refreshExpiresAt()) {
            throw new IllegalArgumentException("Invalid initial session");
        }
        String expected = expectedDeviceSession == null ? "" : expectedDeviceSession;
        if (!expected.isEmpty() && owner(expected) != record.userId()) {
            throw new IllegalArgumentException("Cross-account device");
        }

        String deviceId = blankToNull(record.metadata().deviceId());
        // 设备唯一约束表达「一台设备一个当前会话」：占位者必须先让位，否则插入会撞唯一键
        releaseDevice(userIdOf(record), deviceId);

        int inserted;
        try {
            inserted = jdbcTemplate.update(INSERT_SQL, bindInsert(record, deviceId));
        } catch (DuplicateKeyException conflict) {
            // 主键冲突 = 同一会话 ID 重复创建（重放），按未创建处理
            log.debug("会话 ID 已存在，跳过创建: sessionId={}", record.sessionId());
            return false;
        }
        if (inserted == 0) {
            return false;
        }
        // 显式传入的旧设备会话（跨设备登录取代）一并作废
        if (!expected.isEmpty() && !expected.equals(record.sessionId())) {
            jdbcTemplate.update(REVOKE_SQL, REVOKED, expected);
        }
        return true;
    }

    private long userIdOf(SessionRecord record) {
        return record.userId();
    }

    private Object[] bindInsert(SessionRecord record, String deviceId) {
        return new Object[]{
                record.sessionId(), record.userId(), record.authVersion(), record.revision(),
                record.state(), record.createdAt(), record.expiresAt(),
                record.refreshExpiresAt(), record.lastSeenAt(), record.refreshDigest(),
                record.accessFingerprint(), record.accessExpiresAt(),
                text(record.previousAccessFingerprint()), record.previousAccessExpiresAt(),
                text(record.previousRefreshFingerprint()), record.previousRefreshValidUntil(),
                deviceId, text(record.metadata().username()), text(record.metadata().realName()),
                text(record.metadata().clientIp()), text(record.metadata().userAgent())
        };
    }

    /**
     * 让出同账号同设备的唯一槽位，确保新会话能插入。
     *
     * <p>MySQL 唯一索引不区分 {@code state}：仅把旧会话标记为 REVOKED 仍占着
     * {@code (user_id, device_id)}，新会话插入会撞唯一键。因此必须把旧行的
     * {@code device_id} 置为 NULL——NULL 不参与唯一性比较，同时保留旧会话记录供审计。</p>
     */
    private void releaseDevice(long userId, String deviceId) {
        if (deviceId == null) {
            return;
        }
        jdbcTemplate.update(
                "UPDATE system_user_session SET state = ?, refresh_digest = '', "
                        + "device_id = NULL, revision = revision + 1 "
                        + "WHERE user_id = ? AND device_id = ?",
                REVOKED, userId, deviceId);
    }

    /**
     * 消费当前 refresh 凭据，并把它降级为宽限期回放指纹。
     *
     * <p>对应原 CONSUME：状态与版本匹配、摘要匹配且非空、两个过期时间都未到。</p>
     */
    @Override
    public boolean consume(String sessionId, long revision, String expectedDigest, long replayGraceUntil) {
        if (expectedDigest == null || expectedDigest.isBlank()) {
            return false;
        }
        long now = clock.millis();
        return jdbcTemplate.update("""
                UPDATE system_user_session
                   SET previous_refresh_fingerprint = ?,
                       previous_refresh_valid_until = ?,
                       refresh_digest = '',
                       revision = revision + 1
                 WHERE session_id = ? AND state = ? AND revision = ? AND refresh_digest = ?
                   AND expires_at > ? AND refresh_expires_at > ?
                """, expectedDigest, replayGraceUntil, sessionId, ACTIVE, revision,
                expectedDigest, now, now) > 0;
    }

    /**
     * 发布新的凭据对，并把旧 access 摘要降级为宽限指纹。
     *
     * <p>对应原 PUBLISH 的全部前置校验：绝对过期与当前 refresh 过期都必须未到；
     * 新过期时间不得越过绝对过期；非 direct 路径要求当前 refresh 已被消费（摘要为空）；
     * 上一枚 access 的宽限不超过 30 秒（原脚本 {@code math.min(previousExpiry, now+30000)}）。</p>
     */
    @Override
    public boolean publish(String sessionId, long revision, String newDigest, String accessFingerprint,
                           long accessExpiresAt, long refreshExpiresAt, long now, boolean direct) {
        return jdbcTemplate.update("""
                UPDATE system_user_session
                   SET previous_access_fingerprint = access_fingerprint,
                       previous_access_expires_at = LEAST(access_expires_at, ?),
                       refresh_digest = ?,
                       access_fingerprint = ?,
                       access_expires_at = ?,
                       refresh_expires_at = ?,
                       last_seen_at = ?,
                       revision = revision + 1
                 WHERE session_id = ?
                   AND state = ?
                   AND revision = ?
                   AND expires_at > ?
                   AND refresh_expires_at > ?
                   AND ? <= expires_at
                   AND ? <= expires_at
                   AND (? = 1 OR refresh_digest = '')
                """,
                now + 30_000L, newDigest, accessFingerprint, accessExpiresAt, refreshExpiresAt,
                now,
                sessionId, ACTIVE, revision,
                now, now,
                accessExpiresAt, refreshExpiresAt,
                direct ? 1 : 0) > 0;
    }

    /**
     * 作废会话。已是 REVOKED 时视为幂等成功，与原 REVOKE 脚本一致。
     */
    @Override
    public boolean revoke(String sessionId, long revision, long now) {
        int updated = jdbcTemplate.update("""
                UPDATE system_user_session
                   SET state = ?, refresh_digest = '', revision = revision + 1
                 WHERE session_id = ? AND state = ? AND revision = ?
                """, REVOKED, sessionId, ACTIVE, revision);
        if (updated > 0) {
            return true;
        }
        List<String> states = jdbcTemplate.queryForList(
                "SELECT state FROM system_user_session WHERE session_id = ?", String.class, sessionId);
        return !states.isEmpty() && REVOKED.equals(states.get(0));
    }

    // ==================== 查询与统计（精确） ====================

    @Override
    public SessionPage query(int offset, int limit) {
        return query(offset, limit, null, null);
    }

    @Override
    public SessionPage query(int offset, int limit, Set<Long> userIds, String clientIp) {
        if (userIds != null && (userIds.size() > 500
                || userIds.stream().anyMatch(id -> id == null || id <= 0))) {
            throw new IllegalArgumentException("Narrow the account filter to at most 500 positive IDs");
        }
        if (offset < 0 || offset > 100_000 || limit < 1 || limit > MAX_QUERY_SIZE) {
            throw new IllegalArgumentException("Session query out of bounds");
        }
        long now = clock.millis();
        if (userIds != null && userIds.isEmpty()) {
            return new SessionPage(List.of(), 0, offset, false, now);
        }

        StringBuilder where = new StringBuilder(" WHERE state = ? AND expires_at > ?");
        List<Object> args = new ArrayList<>(List.of(ACTIVE, now));
        if (userIds != null) {
            where.append(" AND user_id IN (")
                    .append(String.join(",", Collections.nCopies(userIds.size(), "?")))
                    .append(')');
            userIds.stream().sorted().forEach(args::add);
        }
        boolean hasIp = clientIp != null && !clientIp.isBlank();
        if (hasIp) {
            where.append(" AND client_ip = ?");
            args.add(clientIp);
        }

        Long matched = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system_user_session" + where, Long.class, args.toArray());
        long total = matched == null ? 0L : matched;
        if (total > MAX_FILTERED_ROWS) {
            throw new BusinessException(400, "匹配会话超过5000条，请缩小账号或IP筛选范围");
        }

        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(limit);
        pageArgs.add(offset);
        List<SessionRecord> records = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM system_user_session" + where
                        + " ORDER BY created_at DESC, session_id ASC LIMIT ? OFFSET ?",
                ROW_MAPPER, pageArgs.toArray());

        int next = offset + records.size();
        return new SessionPage(List.copyOf(records), total, next, next < total, now);
    }

    /**
     * 精确在线统计：主数据即索引，不再需要采样估算。
     */
    @Override
    public SessionStats stats() {
        long now = clock.millis();
        Long terminals = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM system_user_session WHERE state = ? AND expires_at > ?",
                Long.class, ACTIVE, now);
        Long users = jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT user_id) FROM system_user_session WHERE state = ? AND expires_at > ?",
                Long.class, ACTIVE, now);
        return new SessionStats(users == null ? 0L : users, terminals == null ? 0L : terminals, now);
    }

    // ==================== 辅助 ====================

    private static SessionRecord map(ResultSet rs) throws SQLException {
        return new SessionRecord(
                rs.getString("session_id"),
                rs.getLong("user_id"),
                rs.getLong("auth_version"),
                rs.getLong("revision"),
                rs.getString("state"),
                rs.getLong("created_at"),
                rs.getLong("expires_at"),
                rs.getLong("refresh_expires_at"),
                rs.getLong("last_seen_at"),
                rs.getString("refresh_digest"),
                rs.getString("access_fingerprint"),
                rs.getLong("access_expires_at"),
                rs.getString("previous_access_fingerprint"),
                rs.getLong("previous_access_expires_at"),
                rs.getString("previous_refresh_fingerprint"),
                rs.getLong("previous_refresh_valid_until"),
                new TerminalMetadata(
                        text(rs.getString("device_id")),
                        text(rs.getString("username")),
                        text(rs.getString("real_name")),
                        text(rs.getString("client_ip")),
                        text(rs.getString("user_agent"))));
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    static final class CorruptSessionException extends IllegalStateException {
        CorruptSessionException(String message) {
            super(message);
        }
    }
}
