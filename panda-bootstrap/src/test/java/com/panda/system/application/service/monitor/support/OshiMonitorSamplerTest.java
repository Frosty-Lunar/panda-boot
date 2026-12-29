package com.panda.system.application.service.monitor.support;

import com.panda.system.application.service.monitor.support.OshiMonitorSampler;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OshiMonitorSamplerTest {

    private static final double DELTA = 0.01D;

    @Test
    void processCpuPercentUsesTickDeltaBetweenSamples() {
        // 1 秒内累计 150ms 的 CPU 时间，8 核机器 → 150/1000*100/8 = 1.875%，四舍五入两位小数
        double percent = OshiMonitorSampler.processCpuPercent(
                1_000L, 500L, 2_000L,
                550L, 2_100L,
                60_000L, 2_000L, 8);

        assertEquals(1.88D, percent, DELTA);
    }

    @Test
    void processCpuPercentFallsBackToCumulativeForFirstSample() {
        // 首次见到进程：累计口径 10s 运行时长中 1s 的 CPU 时间，4 核 → 1000/10000*100/4 = 2.5%
        double percent = OshiMonitorSampler.processCpuPercent(
                0L, 0L, 0L,
                400L, 600L,
                10_000L, 50_000L, 4);

        assertEquals(2.5D, percent, DELTA);
    }

    @Test
    void processCpuPercentClampsToHundred() {
        // 差值超过采样间隔（异常数据）时钳制到 100%
        double percent = OshiMonitorSampler.processCpuPercent(
                1_000L, 0L, 0L,
                9_000L, 9_000L,
                60_000L, 2_000L, 2);

        assertEquals(100D, percent, DELTA);
    }

    @Test
    void processCpuPercentReturnsZeroForDegenerateInputs() {
        // 无运行时长信息时返回 0
        assertEquals(0D, OshiMonitorSampler.processCpuPercent(
                0L, 0L, 0L,
                0L, 0L,
                0L, 50_000L, 4), DELTA);
        // 两次采样 tick 未增长（进程空闲）时返回 0
        assertEquals(0D, OshiMonitorSampler.processCpuPercent(
                5_000L, 100L, 100L,
                100L, 100L,
                60_000L, 6_000L, 4), DELTA);
        // tick 倒挂（异常数据）时差值钳制为 0
        assertEquals(0D, OshiMonitorSampler.processCpuPercent(
                5_000L, 800L, 900L,
                700L, 600L,
                60_000L, 6_000L, 4), DELTA);
    }

    @Test
    void processCpuPercentTreatsZeroCpuCountAsSingleCore() {
        double percent = OshiMonitorSampler.processCpuPercent(
                0L, 0L, 0L,
                500L, 500L,
                10_000L, 20_000L, 0);

        assertEquals(10D, percent, DELTA);
    }
}
