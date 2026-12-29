package com.panda.security.auth;

import java.util.List;
import java.util.Set;

/** Authoritative session state. Implementations must never turn a missing/terminal record active. */
public interface SystemSessionStore {
    record TerminalMetadata(String deviceId, String username, String realName, String clientIp, String userAgent) {}

    record SessionRecord(String sessionId, long userId, long authVersion, long revision, String state,
                         long createdAt, long expiresAt, long refreshExpiresAt, long lastSeenAt,
                         String refreshDigest, String accessFingerprint, long accessExpiresAt,
                         String previousAccessFingerprint, long previousAccessExpiresAt,
                         String previousRefreshFingerprint, long previousRefreshValidUntil,
                         TerminalMetadata metadata) {
        public boolean active(long now) {
            return "ACTIVE".equals(state) && expiresAt > now;
        }
    }

    record SessionPage(List<SessionRecord> records, long total, int nextOffset, boolean hasMore,
                       long sampledAt) {}
    record SessionStats(long onlineUserCount, long onlineTerminalCount, long sampledAt) {}

    /** 会话标识格式，形如 {@code <用户ID>.<32位十六进制>}。 */
    java.util.regex.Pattern SESSION_ID = java.util.regex.Pattern.compile("[1-9][0-9]{0,18}\\.[0-9a-f]{32}");
    /** 分页查询单页上限。 */
    int MAX_QUERY_SIZE = 200;
    /** 按账号/地址筛选时的匹配条数上限，超出则要求调用方缩小范围。 */
    int MAX_FILTERED_ROWS = 5_000;

    /**
     * 从会话标识解析所有者账号 ID。
     *
     * <p>属于格式契约而非存储实现细节，放在接口上避免调用方依赖具体实现类。</p>
     */
    static long owner(String sessionId) {
        if (sessionId == null || !SESSION_ID.matcher(sessionId).matches()) {
            throw new IllegalArgumentException("Invalid session ID");
        }
        long id = Long.parseLong(sessionId.substring(0, sessionId.indexOf('.')));
        if (id <= 0) {
            throw new IllegalArgumentException("Invalid session owner");
        }
        return id;
    }

    SessionRecord find(String sessionId);
    String findDeviceSession(long userId, String deviceId);
    boolean create(SessionRecord record, String expectedDeviceSession);
    /** Marks the presented refresh credential as consumed; keeps it as the grace-replay fingerprint until {@code replayGraceUntil}. */
    boolean consume(String sessionId, long revision, String expectedDigest, long replayGraceUntil);
    /** {@code direct} publishes from a current (non-consumed) record: used only for in-grace replays of the previous refresh credential. */
    boolean publish(String sessionId, long revision, String newDigest, String accessFingerprint,
                    long accessExpiresAt, long refreshExpiresAt, long now, boolean direct);
    boolean revoke(String sessionId, long revision, long now);
    SessionPage query(int offset, int limit);
    SessionPage query(int offset, int limit, Set<Long> userIds, String clientIp);
    SessionStats stats();
}
