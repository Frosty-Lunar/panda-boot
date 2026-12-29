package com.panda.system.application.service.monitor.support;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import java.util.Collection;
import java.util.concurrent.TimeUnit;

/**
 * Actuator / Micrometer 指标读取器。
 *
 * <p>以 MeterRegistry 作为运行期指标的单一事实来源（与 Spring Boot Admin
 * 消费 Actuator 端点的口径一致），集中封装 CPU、JVM、HTTP 指标的读取与钳制逻辑，
 * 使监控编排层只做组装，不感知指标存储细节。</p>
 */
public class ActuatorMetricReader {

    private final MeterRegistry meterRegistry;

    public ActuatorMetricReader(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    /**
     * 读取 Gauge 原始值，不存在或非有限值时返回 {@code null}。
     */
    public Double gaugeValue(String name) {
        Gauge gauge = meterRegistry.find(name).gauge();
        if (gauge == null) {
            return null;
        }
        double value = gauge.value();
        return Double.isFinite(value) ? value : null;
    }

    /**
     * 读取 0~1 区间的占比 Gauge 并换算为 0~100 的百分比，越界值会被钳制。
     */
    public Double gaugePercent(String name) {
        Double value = gaugeValue(name);
        if (value == null) {
            return null;
        }
        return round(Math.max(0D, Math.min(1D, value)) * 100D);
    }

    /**
     * 按标签汇总同名 Gauge（如 JVM 各内存池），返回四舍五入后的合计值。
     */
    public Long gaugeSumLong(String name, String tagKey, String tagValue) {
        Collection<Gauge> gauges = meterRegistry.find(name).tag(tagKey, tagValue).gauges();
        if (gauges.isEmpty()) {
            return null;
        }
        double value = gauges.stream()
                .mapToDouble(Gauge::value)
                .filter(metricValue -> Double.isFinite(metricValue) && metricValue >= 0D)
                .sum();
        return Math.round(value);
    }

    /**
     * 汇总 {@code http.server.requests} Timer：请求数、5xx 错误数、平均耗时与最大耗时。
     * 未注册该指标时返回各字段均为 {@code null} 的 {@link HttpMetrics#unavailable()}。
     */
    public HttpMetrics httpMetrics() {
        Collection<Timer> timers = meterRegistry.find("http.server.requests").timers();
        if (timers.isEmpty()) {
            return HttpMetrics.unavailable();
        }
        double requestCount = timers.stream().mapToDouble(Timer::count).sum();
        double errorCount = timers.stream()
                .filter(this::isServerErrorTimer)
                .mapToDouble(Timer::count)
                .sum();
        double totalDurationMillis = timers.stream()
                .mapToDouble(timer -> timer.totalTime(TimeUnit.MILLISECONDS))
                .sum();
        double maxDurationMillis = timers.stream()
                .mapToDouble(timer -> timer.max(TimeUnit.MILLISECONDS))
                .max()
                .orElse(0D);
        double averageDurationMillis = requestCount > 0D ? totalDurationMillis / requestCount : 0D;
        return new HttpMetrics(
                round(requestCount),
                round(errorCount),
                round(averageDurationMillis),
                round(maxDurationMillis));
    }

    private boolean isServerErrorTimer(Timer timer) {
        String outcome = timer.getId().getTag("outcome");
        if ("SERVER_ERROR".equals(outcome)) {
            return true;
        }
        String status = timer.getId().getTag("status");
        return status != null && status.startsWith("5");
    }

    private double round(double value) {
        return Math.round(value * 100D) / 100D;
    }

    /**
     * HTTP 服务器请求指标快照。
     */
    public record HttpMetrics(
            Double requestCount,
            Double errorCount,
            Double averageDurationMillis,
            Double maxDurationMillis) {

        static HttpMetrics unavailable() {
            return new HttpMetrics(null, null, null, null);
        }
    }
}
