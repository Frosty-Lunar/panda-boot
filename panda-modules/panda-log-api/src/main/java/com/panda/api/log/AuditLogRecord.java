package com.panda.api.log;

public record AuditLogRecord(Long id, AuditLogEvent event) {
}
