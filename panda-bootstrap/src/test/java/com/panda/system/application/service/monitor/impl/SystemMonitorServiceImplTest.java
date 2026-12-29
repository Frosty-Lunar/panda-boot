package com.panda.system.application.service.monitor.impl;

import com.panda.system.application.service.monitor.impl.SystemMonitorServiceImpl;
import com.panda.system.domain.vo.monitor.SystemMonitorSummaryVO;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemMonitorServiceImplTest {

    private static final double DELTA = 0.001D;

    @Test
    void getSystemSummaryReadsApplicationMetricsFromMicrometerRegistry() {
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        registerGauge(meterRegistry, "process.uptime", 12.345D);
        registerGauge(meterRegistry, "process.cpu.usage", 0.1234D);
        registerGauge(meterRegistry, "system.cpu.usage", 0.5678D);
        registerGauge(meterRegistry, "jvm.memory.used", 100L, "area", "heap", "id", "heap-one");
        registerGauge(meterRegistry, "jvm.memory.used", 50L, "area", "heap", "id", "heap-two");
        registerGauge(meterRegistry, "jvm.memory.max", 300L, "area", "heap", "id", "heap-one");
        registerGauge(meterRegistry, "jvm.memory.max", 200L, "area", "heap", "id", "heap-two");
        registerGauge(meterRegistry, "jvm.memory.used", 40L, "area", "nonheap", "id", "nonheap-one");
        registerGauge(meterRegistry, "jvm.memory.used", 20L, "area", "nonheap", "id", "nonheap-two");
        registerGauge(meterRegistry, "jvm.memory.max", 80L, "area", "nonheap", "id", "nonheap-one");
        registerGauge(meterRegistry, "jvm.memory.max", 40L, "area", "nonheap", "id", "nonheap-two");
        registerGauge(meterRegistry, "jvm.threads.live", 17.0D);
        registerGauge(meterRegistry, "jvm.threads.daemon", 7.0D);
        recordHttpRequest(meterRegistry, "200", "SUCCESS", 100L, 300L);
        recordHttpRequest(meterRegistry, "500", "SERVER_ERROR", 500L);

        SystemMonitorSummaryVO.ApplicationMetricsVO application = new SystemMonitorServiceImpl(meterRegistry)
                .getSystemSummary()
                .getApplication();

        assertNotNull(application);
        assertNull(application.getErrorMessage());
        assertEquals(12_345L, application.getProcessUptimeMillis());
        assertEquals(12.34D, application.getProcessCpuUsage(), DELTA);
        assertEquals(56.78D, application.getSystemCpuUsage(), DELTA);
        assertEquals(30.0D, application.getJvmHeapUsage(), DELTA);
        assertEquals(150L, application.getJvmHeapUsedBytes());
        assertEquals(500L, application.getJvmHeapMaxBytes());
        assertEquals(60L, application.getJvmNonHeapUsedBytes());
        assertEquals(120L, application.getJvmNonHeapMaxBytes());
        assertEquals(17.0D, application.getJvmThreadLiveCount(), DELTA);
        assertEquals(7.0D, application.getJvmThreadDaemonCount(), DELTA);
        assertEquals(3.0D, application.getHttpRequestCount(), DELTA);
        assertEquals(1.0D, application.getHttpErrorCount(), DELTA);
        assertEquals(300.0D, application.getHttpAvgDurationMillis(), DELTA);
        assertEquals(500.0D, application.getHttpMaxDurationMillis(), DELTA);
    }

    @Test
    void getSystemSummaryClampsOutOfRangeCpuGauges() {
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        registerGauge(meterRegistry, "process.cpu.usage", -1D);
        registerGauge(meterRegistry, "system.cpu.usage", 1.2D);

        SystemMonitorSummaryVO.ApplicationMetricsVO application = new SystemMonitorServiceImpl(meterRegistry)
                .getSystemSummary()
                .getApplication();

        assertEquals(0D, application.getProcessCpuUsage(), DELTA);
        assertEquals(100D, application.getSystemCpuUsage(), DELTA);
    }

    @Test
    void getSystemSummaryReturnsApplicationSectionWithoutErrorWhenNoMetricsAreRegistered() {
        SystemMonitorSummaryVO.ApplicationMetricsVO application = new SystemMonitorServiceImpl(new SimpleMeterRegistry())
                .getSystemSummary()
                .getApplication();

        assertNotNull(application);
        assertNull(application.getErrorMessage());
        assertNull(application.getProcessUptimeMillis());
        assertNull(application.getProcessCpuUsage());
        assertNull(application.getSystemCpuUsage());
        assertNull(application.getJvmHeapUsage());
        assertNull(application.getJvmHeapUsedBytes());
        assertNull(application.getJvmHeapMaxBytes());
        assertNull(application.getJvmNonHeapUsedBytes());
        assertNull(application.getJvmNonHeapMaxBytes());
        assertNull(application.getJvmThreadLiveCount());
        assertNull(application.getJvmThreadDaemonCount());
        assertNull(application.getHttpRequestCount());
        assertNull(application.getHttpErrorCount());
        assertNull(application.getHttpAvgDurationMillis());
        assertNull(application.getHttpMaxDurationMillis());
    }

    @Test
    void taskResultCancelsTimedOutTaskAndReturnsFallback() throws InterruptedException {
        FutureTask<String> task = new FutureTask<>(() -> "not-started");
        AtomicReference<Throwable> fallbackCause = new AtomicReference<>();

        String result = SystemMonitorServiceImpl.taskResult(
                task,
                cause -> {
                    fallbackCause.set(cause);
                    return "fallback";
                },
                System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(10));

        assertEquals("fallback", result);
        assertTrue(task.isCancelled());
        assertTrue(fallbackCause.get() instanceof TimeoutException);
    }

    private static void registerGauge(SimpleMeterRegistry meterRegistry, String name, double value) {
        AtomicReference<Double> holder = new AtomicReference<>(value);
        Gauge.builder(name, holder, AtomicReference::get)
                .strongReference(true)
                .register(meterRegistry);
    }

    private static void registerGauge(SimpleMeterRegistry meterRegistry, String name, long value, String... tags) {
        AtomicLong holder = new AtomicLong(value);
        Gauge.builder(name, holder, AtomicLong::doubleValue)
                .tags(tags)
                .strongReference(true)
                .register(meterRegistry);
    }

    private static void recordHttpRequest(SimpleMeterRegistry meterRegistry, String status, String outcome, long... durationsMillis) {
        Timer timer = Timer.builder("http.server.requests")
                .tag("status", status)
                .tag("outcome", outcome)
                .register(meterRegistry);
        for (long durationMillis : durationsMillis) {
            timer.record(durationMillis, TimeUnit.MILLISECONDS);
        }
    }
}
