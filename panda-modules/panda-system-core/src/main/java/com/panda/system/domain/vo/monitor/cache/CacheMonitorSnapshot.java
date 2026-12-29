package com.panda.system.domain.vo.monitor.cache;

import java.util.List;

/**
 * Redis 缓存监控的轻量快照。
 * <p>
 * 所有时间均为 Unix epoch 毫秒或字段名明确标识的秒；字节字段均以 {@code Bytes} 结尾；
 * 累计计数均以 {@code Total} 结尾。无法从 Redis INFO 可靠取得的值保持 {@code null}，
 * 不以零值代替。
 * </p>
 */
public record CacheMonitorSnapshot(
        boolean available,
        String reason,
        long sampledAt,
        Status status,
        Throughput throughput,
        Keyspace keyspace,
        Memory memory,
        Clients clients,
        Events events,
        Persistence persistence,
        Replication replication) {

    public record Status(
            boolean available,
            String reason,
            String redisVersion,
            Long uptimeSeconds) {
    }

    /** 当前吞吐、累计计数和基于相邻样本计算的区间指标。 */
    public record Throughput(
            boolean available,
            String reason,
            Long instantaneousOpsPerSecond,
            Long totalCommandsProcessed,
            Long keyspaceHitsTotal,
            Long keyspaceMissesTotal,
            Double hitRatePercent,
            Double commandRatePerSecond) {
    }

    /** INFO keyspace 的数据库明细及汇总。 */
    public record Keyspace(
            boolean available,
            String reason,
            List<Database> databases,
            Long keysTotal,
            Long expiresTotal) {
    }

    public record Database(
            String database,
            Long keys,
            Long expires,
            Long avgTtlMillis) {
    }

    /** Redis 内存 gauge。maxmemory=0 时 {@code maxMemoryUnlimited=true} 且压力为 null。 */
    public record Memory(
            boolean available,
            String reason,
            Long usedMemoryBytes,
            Long usedMemoryDatasetBytes,
            Long usedMemoryOverheadBytes,
            Long usedMemoryRssBytes,
            Long usedMemoryPeakBytes,
            Long maxMemoryBytes,
            Boolean maxMemoryUnlimited,
            Double pressurePercent,
            String evictionPolicy) {
    }

    public record Clients(
            boolean available,
            String reason,
            Long connectedClients,
            Long blockedClients,
            Long rejectedConnectionsTotal) {
    }

    public record Events(
            boolean available,
            String reason,
            Long expiredKeysTotal,
            Long evictedKeysTotal) {
    }

    public record Persistence(
            boolean available,
            String reason,
            Boolean rdbBackgroundSaveInProgress,
            Long rdbLastSaveEpochSeconds,
            String rdbLastBackgroundSaveStatus,
            Boolean aofEnabled,
            Boolean aofRewriteInProgress,
            String aofLastRewriteStatus) {
    }

    public record Replication(
            boolean available,
            String reason,
            String role,
            Long connectedReplicas,
            String masterLinkStatus) {
    }

    public static CacheMonitorSnapshot unavailable(long sampledAt, String reason) {
        String unavailableReason = reason == null ? "Redis INFO 不可用" : reason;
        return new CacheMonitorSnapshot(
                false,
                unavailableReason,
                sampledAt,
                new Status(false, unavailableReason, null, null),
                new Throughput(false, unavailableReason, null, null, null, null, null, null),
                new Keyspace(false, unavailableReason, List.of(), null, null),
                new Memory(false, unavailableReason, null, null, null, null, null, null, null, null, null),
                new Clients(false, unavailableReason, null, null, null),
                new Events(false, unavailableReason, null, null),
                new Persistence(false, unavailableReason, null, null, null, null, null, null),
                new Replication(false, unavailableReason, null, null, null));
    }
}