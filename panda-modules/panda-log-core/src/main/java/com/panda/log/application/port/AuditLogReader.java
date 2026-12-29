package com.panda.log.application.port;

import com.panda.api.log.AuditLogRecord;
import com.panda.log.api.AuditLogPage;
import com.panda.log.api.AuditLogQuery;

import java.util.Optional;

public interface AuditLogReader {
    AuditLogPage findAuditLogs(AuditLogQuery query);

    Optional<AuditLogRecord> findAuditLog(long id);
}
