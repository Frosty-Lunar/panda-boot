package com.panda.api.log;

import java.time.LocalDateTime;
import java.util.Objects;

/** detail is a bounded, sanitized JSON snapshot, never a live business object. */
public record AuditLogEvent(LogType type, LocalDateTime recordedAt, LogActor actor,
                            String businessType, String businessId, String action, String detail)
        implements LogEvent {
    public AuditLogEvent {
        Objects.requireNonNull(type);
        Objects.requireNonNull(recordedAt);
        Objects.requireNonNull(actor);
        if (type == LogType.API || type == LogType.LOGIN) {
            throw new IllegalArgumentException("API and login logs have dedicated event types");
        }
    }
}
