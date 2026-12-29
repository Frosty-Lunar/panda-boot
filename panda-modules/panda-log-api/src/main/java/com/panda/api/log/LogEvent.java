package com.panda.api.log;

/** Immutable snapshots only; request, entity and SDK objects must not enter the queue. */
public sealed interface LogEvent permits ApiLogEvent, LoginLogEvent, AuditLogEvent {
    LogType type();
}
