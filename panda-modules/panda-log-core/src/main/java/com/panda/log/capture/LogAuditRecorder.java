package com.panda.log.capture;

import com.panda.api.log.*;
import com.panda.common.exception.BusinessException;
import com.panda.log.store.mysql.MysqlLogStorage;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class LogAuditRecorder implements LogAuditApi {
    private final LogEventPublisher publisher;
    private final MysqlLogStorage storage;
    private final ObjectProvider<LogActorProvider> actors;
    private final LogSanitizer sanitizer;

    public LogAuditRecorder(LogEventPublisher publisher, MysqlLogStorage storage, ObjectProvider<LogActorProvider> actors, LogSanitizer sanitizer) {
        this.publisher = publisher;
        this.storage = storage;
        this.actors = actors;
        this.sanitizer = sanitizer;
    }

    @Override
    public void operation(String businessType, String businessId, String action, Map<String, ?> detail) {
        AuditLogEvent event = event(LogType.OPERATION, businessType, businessId, action, detail);
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    // The consumer, not this committed transaction's thread, opens the storage transaction.
                    publishOperation(event);
                }
            });
        } else {
            publishOperation(event);
        }
    }

    private void publishOperation(AuditLogEvent event) {
        try {
            publisher.publish(event);
        } catch (RuntimeException failure) {
            // Observability failure must not make an already committed operation appear to fail.
            log.warn("Operation audit delivery failed: {}", failure.getClass().getSimpleName());
        }
    }

    @Override
    public void dataChanged(String table, String rowId, String action, Map<String, ?> before, Map<String, ?> after) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Data-change audit requires an active business transaction");
        }
        var changes = new java.util.LinkedHashMap<String, Object>();
        changes.put("before", before);
        changes.put("after", after);
        // REQUIRED in the MySQL plugin joins the business transaction; do not queue or swallow errors.
        storage.writeAll(List.of(event(LogType.DATA_CHANGE, table, rowId, action, changes)));
    }

    public void exception(Throwable failure) {
        // Exception messages and causes can contain SQL credentials or request bodies. Capture frames only.
        List<String> frames = Arrays.stream(failure.getStackTrace()).limit(64)
                .map(StackTraceElement::toString).toList();
        String type = failure.getClass().getName();
        String fingerprint = fingerprint(type + "\n" + String.join("\n", frames));
        publisher.publish(event(LogType.EXCEPTION, null, null, type,
                Map.of("exceptionType", type, "fingerprint", fingerprint, "stackFrames", frames)));
    }

    private AuditLogEvent event(LogType type, String businessType, String businessId,
                                String action, Map<String, ?> detail) {
        return new AuditLogEvent(type, LocalDateTime.now(), currentActor(),
                bounded(businessType, 128), bounded(businessId, 128), bounded(action, 256), sanitizer.snapshot(detail));
    }

    private LogActor currentActor() {
        LogActor scoped = LogScope.current();
        if (scoped != LogActor.SYSTEM) {
            return scoped;
        }
        try {
            LogActorProvider provider = actors.getIfAvailable();
            LogActor actor = provider == null ? null : provider.currentActor();
            if (actor != null) {
                return actor;
            }
        } catch (RuntimeException ignored) {
            // An unavailable authentication backend must not prevent recording a system exception.
        }
        return new LogActor(null, null, null, MDC.get("traceId"));
    }

    private static String bounded(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    private static String fingerprint(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the JDK", impossible);
        }
    }
}
