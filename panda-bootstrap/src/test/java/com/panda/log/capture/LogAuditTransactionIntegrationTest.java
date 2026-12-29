package com.panda.log.capture;

import com.panda.api.log.LogActor;
import com.panda.api.log.LogAuditApi;
import com.panda.api.log.LogScope;
import com.panda.log.store.mysql.audit.AuditLogEntity;
import com.panda.log.store.mysql.audit.AuditLogMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "db-scheduler.enabled=false")
class LogAuditTransactionIntegrationTest {
    @Autowired private LogAuditApi audit;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AuditLogMapper markerMapper;
    @Autowired private PlatformTransactionManager transactions;
    private final String rowId = UUID.randomUUID().toString();

    @AfterEach
    void cleanOnlyThisTestRows() {
        jdbc.update("DELETE FROM system_audit_log WHERE business_id = ?", rowId);
    }

    @Test
    void businessWriteAndExplicitDataChangeCommitTogether() {
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            writeBusinessMarker();
            audit.dataChanged("audit-transaction-test", rowId, "UPDATE", Map.of("value", 1), Map.of("value", 2));
        });
        assertEquals(2, countRows());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM system_audit_log "
                + "WHERE business_id = ? AND log_type = 'DATA_CHANGE'", Integer.class, rowId));
    }

    @Test
    void businessRollbackAlsoRollsBackAudit() {
        assertThrows(IllegalStateException.class, () -> new TransactionTemplate(transactions)
                .executeWithoutResult(status -> {
                    writeBusinessMarker();
                    audit.dataChanged("audit-transaction-test", rowId, "UPDATE", Map.of(), Map.of("value", 2));
                    throw new IllegalStateException("test rollback");
                }));
        assertEquals(0, countRows());
    }

    @Test
    void rejectedAuditRollsBackEarlierBusinessWrite() {
        assertThrows(RuntimeException.class, () -> new TransactionTemplate(transactions)
                .executeWithoutResult(status -> {
                    writeBusinessMarker();
                    // Reject an oversized actor username; no real user or business data is changed.
                    LogScope.run(new LogActor(null, "x".repeat(101), null, null), () ->
                            audit.dataChanged("audit-transaction-test", rowId, "UPDATE", Map.of(), Map.of()));
                }));
        assertEquals(0, countRows());
    }

    private void writeBusinessMarker() {
        // Use the same MyBatis-Flex transaction mechanism as business mappers, without touching business data.
        var marker = new AuditLogEntity();
        marker.setId(UUID.randomUUID().getMostSignificantBits() | Long.MIN_VALUE);
        marker.setLogType("OPERATION");
        marker.setRecordedAt(java.time.LocalDateTime.now());
        marker.setBusinessType("transaction-test-marker");
        marker.setBusinessId(rowId);
        marker.setAction("TEST");
        marker.setDetail("{}");
        assertEquals(1, markerMapper.insert(marker));
    }

    private int countRows() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM system_audit_log WHERE business_id = ?", Integer.class, rowId);
    }
}
