package com.panda.api.log;

/** Best-effort observability channel. Transactional data-change audits use LogAuditApi instead. */
public interface LogEventPublisher {
    void publish(LogEvent event);
}
