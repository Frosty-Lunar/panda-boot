package com.panda.log.api;

import com.panda.api.log.AuditLogRecord;

import java.util.List;

public record AuditLogPage(List<AuditLogRecord> records, long total) {
    public AuditLogPage {
        records = List.copyOf(records);
    }
}
