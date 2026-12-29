package com.panda.log.application.capture;

import com.panda.api.log.LogEvent;
import com.panda.api.log.LogEventPublisher;
import com.panda.api.log.LogType;
import com.panda.log.application.port.LogEventStore;
import com.panda.log.application.port.LogFallback;
import com.panda.log.capture.LogBufferProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

/** One virtual consumer bounds database concurrency as well as memory consumption. */
@Slf4j
@Component
@EnableConfigurationProperties(LogBufferProperties.class)
public class LogDispatcher implements LogEventPublisher, SmartLifecycle {
    private final LogEventStore storage;
    private final LogFallback fallback;
    private final LogBufferProperties properties;
    private final ArrayBlockingQueue<LogEvent> queue;
    private final ReentrantLock admission = new ReentrantLock();
    private final AtomicLong nextWarning = new AtomicLong();
    private volatile boolean running;
    private volatile Thread worker;

    public LogDispatcher(LogEventStore storage, LogFallback fallback,
                         LogBufferProperties properties) {
        this.storage = storage;
        this.fallback = fallback;
        this.properties = properties;
        this.queue = new ArrayBlockingQueue<>(properties.capacity());
    }

    @Override
    public void start() {
        admission.lock();
        try {
            if (worker != null && worker.isAlive()) {
                return;
            }
            running = true;
            worker = Thread.ofVirtual().name("panda-log-writer").start(this::consume);
        } finally {
            admission.unlock();
        }
    }

    @Override
    public void publish(LogEvent event) {
        Objects.requireNonNull(event);
        if (event.type() == LogType.DATA_CHANGE) {
            throw new IllegalArgumentException("Data-change audits must join the business transaction");
        }
        boolean accepted;
        admission.lock();
        try {
            accepted = running && queue.offer(event);
        } finally {
            admission.unlock();
        }
        if (!accepted) {
            fail(event, "QUEUE_UNAVAILABLE");
        }
    }

    private void consume() {
        try {
            while (running || !queue.isEmpty()) {
                try {
                    LogEvent first = queue.poll(properties.flushInterval().toMillis(), TimeUnit.MILLISECONDS);
                    if (first == null) {
                        continue;
                    }
                    var batch = new ArrayList<LogEvent>(properties.batchSize());
                    batch.add(first);
                    queue.drainTo(batch, properties.batchSize() - 1);
                    writeBatch(List.copyOf(batch));
                } catch (InterruptedException interrupted) {
                    if (!running) {
                        break;
                    }
                }
            }
        } finally {
            admission.lock();
            try {
                running = false;
            } finally {
                admission.unlock();
            }
            var remaining = new ArrayList<LogEvent>();
            queue.drainTo(remaining);
            remaining.forEach(event -> fail(event, "WORKER_UNAVAILABLE"));
        }
    }

    private void writeBatch(List<LogEvent> batch) {
        try {
            storage.writeAll(batch);
        } catch (RuntimeException batchFailure) {
            // Each storage call is atomic; isolate bad records only after the failed batch rolled back.
            for (LogEvent event : batch) {
                try {
                    storage.writeAll(List.of(event));
                } catch (RuntimeException failure) {
                    fail(event, "STORAGE_WRITE_FAILED");
                }
            }
        }
    }

    private void fail(LogEvent event, String reason) {
        try {
            fallback.write(event, reason);
        } catch (RuntimeException failure) {
            log.error("Log fallback failed: type={}, cause={}", event.type(), failure.getClass().getSimpleName());
        }
        long now = System.nanoTime();
        long next = nextWarning.get();
        if (now - next >= 0 && nextWarning.compareAndSet(next, now + TimeUnit.MINUTES.toNanos(1))) {
            log.warn("Log delivery degraded: {}; inspect log-fallback.jsonl", reason);
        }
    }

    @Override
    public void stop() {
        Thread currentWorker;
        admission.lock();
        try {
            running = false;
            currentWorker = worker;
        } finally {
            admission.unlock();
        }
        if (currentWorker != null && currentWorker != Thread.currentThread()) {
            try {
                if (!currentWorker.join(properties.shutdownTimeout())) {
                    currentWorker.interrupt();
                    log.warn("Log shutdown deadline exceeded; an in-flight database batch may still be pending");
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                currentWorker.interrupt();
            }
        }
        var remaining = new ArrayList<LogEvent>();
        queue.drainTo(remaining);
        remaining.forEach(event -> fail(event, "SHUTDOWN_DEADLINE"));
    }

    @Override
    public void stop(Runnable callback) {
        try {
            stop();
        } finally {
            callback.run();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return 0;
    }
}
