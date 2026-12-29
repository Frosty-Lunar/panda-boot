package com.panda.log.api;

import com.panda.api.log.LogType;

import java.time.LocalDateTime;

public record AuditLogQuery(int pageNo, int pageSize, LogType type, String businessType,
                            String businessId, String traceId, LocalDateTime startTime, LocalDateTime endTime) {
    public AuditLogQuery {
        if (pageNo < 1 || pageNo > 1_000_000 || pageSize < 1 || pageSize > 200) {
            throw new IllegalArgumentException("Invalid log pagination");
        }
        if (type == LogType.API || type == LogType.LOGIN) {
            throw new IllegalArgumentException("Use the dedicated API or login log query");
        }
        if (startTime != null && endTime != null && startTime.isAfter(endTime)) {
            throw new IllegalArgumentException("Invalid log time range");
        }
    }
}
