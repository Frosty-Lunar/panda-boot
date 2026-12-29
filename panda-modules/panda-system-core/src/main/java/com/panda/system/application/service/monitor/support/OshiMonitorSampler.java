package com.panda.system.application.service.monitor.support;

import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HWDiskStore;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.hardware.NetworkIF;
import oshi.software.os.OSFileStore;
import oshi.software.os.OSProcess;
import oshi.software.os.OperatingSystem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OSHI 宿主指标采样器。
 *
 * <p>作为 OSHI 原生采样的唯一入口，集中解决三件事：</p>
 * <ul>
 *   <li>宿主清点（文件系统、磁盘、网卡）带 TTL 缓存，REST 轮询与 WebSocket
 *   推送共享同一份快照，避免重复的原生调用；</li>
 *   <li>CPU 使用率基于 tick 差值采样，任意时刻只维护一份上一帧 ticks；</li>
 *   <li>进程 CPU 使用率基于轻量 tick 记录（而非保留整棵 OSProcess 对象）计算差值，
 *   避免长时间持有原生进程句柄。</li>
 * </ul>
 */
public class OshiMonitorSampler {

    /**
     * 进程排行缓存上限：缓存窗口内为多个订阅方（REST / WebSocket）共享排序结果。
     */
    private static final int TOP_PROCESS_CACHE_LIMIT = 64;

    private final SystemInfo systemInfo;
    private final long hostCacheTtlMillis;
    private final long processMemoMillis;

    private long[] previousCpuTicks;
    private Snapshot<List<OSFileStore>> fileStores;
    private Snapshot<List<HWDiskStore>> diskStores;
    private Snapshot<List<NetworkIF>> networkInterfaces;
    private Snapshot<List<ProcessSample>> processSamples;
    private Map<Integer, ProcessTicks> previousProcessTicks = Map.of();

    public OshiMonitorSampler(MonitorProperties properties) {
        this.systemInfo = new SystemInfo();
        this.hostCacheTtlMillis = Math.max(0L, properties.getHostCacheTtlMillis());
        this.processMemoMillis = Math.max(0L, properties.getProcessMemoMillis());
    }

    public HardwareAbstractionLayer hardware() {
        return this.systemInfo.getHardware();
    }

    public OperatingSystem operatingSystem() {
        return this.systemInfo.getOperatingSystem();
    }

    public CentralProcessor processor() {
        return this.hardware().getProcessor();
    }

    public GlobalMemory memory() {
        return this.hardware().getMemory();
    }

    /**
     * 基于 tick 差值采样全系统 CPU 使用率（%），首次调用缺少基准帧时返回 0。
     */
    public synchronized double cpuUsagePercent() {
        long[] currentTicks = this.processor().getSystemCpuLoadTicks();
        long[] previousTicks = this.previousCpuTicks;
        this.previousCpuTicks = currentTicks;
        if (previousTicks == null) {
            return 0D;
        }
        double usage = this.processor().getSystemCpuLoadBetweenTicks(previousTicks) * 100D;
        return round(Math.max(0D, Math.min(100D, usage)));
    }

    /**
     * 文件系统列表（TTL 缓存）。
     */
    public synchronized List<OSFileStore> fileStores() {
        long now = System.currentTimeMillis();
        Snapshot<List<OSFileStore>> cached = this.fileStores;
        if (isFresh(cached, now)) {
            return cached.value();
        }
        List<OSFileStore> value = List.copyOf(this.operatingSystem().getFileSystem().getFileStores());
        this.fileStores = new Snapshot<>(now + this.hostCacheTtlMillis, value);
        return value;
    }

    /**
     * 物理磁盘列表（TTL 缓存）。
     */
    public synchronized List<HWDiskStore> diskStores() {
        long now = System.currentTimeMillis();
        Snapshot<List<HWDiskStore>> cached = this.diskStores;
        if (isFresh(cached, now)) {
            return cached.value();
        }
        List<HWDiskStore> value = List.copyOf(this.hardware().getDiskStores());
        this.diskStores = new Snapshot<>(now + this.hostCacheTtlMillis, value);
        return value;
    }

    /**
     * 网卡列表（TTL 缓存）。
     */
    public synchronized List<NetworkIF> networkInterfaces() {
        long now = System.currentTimeMillis();
        Snapshot<List<NetworkIF>> cached = this.networkInterfaces;
        if (isFresh(cached, now)) {
            return cached.value();
        }
        List<NetworkIF> value = List.copyOf(this.hardware().getNetworkIFs());
        this.networkInterfaces = new Snapshot<>(now + this.hostCacheTtlMillis, value);
        return value;
    }

    /**
     * 采样进程列表并按 CPU 使用率降序返回前 {@code limit} 项。
     * 合并窗口内的重复请求复用同一次快照，窗口外重新采样以推进 CPU 差值基准。
     */
    public synchronized List<ProcessSample> sampleProcesses(int limit) {
        if (limit <= 0) {
            return List.of();
        }
        long now = System.currentTimeMillis();
        List<ProcessSample> samples = null;
        Snapshot<List<ProcessSample>> cached = this.processSamples;
        if (isFresh(cached, now)) {
            samples = cached.value();
        }
        if (samples == null) {
            samples = sampleProcessesNow(now);
            this.processSamples = new Snapshot<>(now + this.processMemoMillis, samples);
        }
        if (samples.size() <= limit) {
            return samples;
        }
        return List.copyOf(samples.subList(0, limit));
    }

    private List<ProcessSample> sampleProcessesNow(long now) {
        GlobalMemory memory = this.memory();
        int cpuCount = Math.max(1, this.processor().getLogicalProcessorCount());
        long totalMemory = memory.getTotal();
        Map<Integer, ProcessTicks> previous = this.previousProcessTicks;
        Map<Integer, ProcessTicks> current = new HashMap<>();
        List<ProcessSample> samples = new ArrayList<>();
        for (OSProcess process : this.operatingSystem().getProcesses(null, null, 0)) {
            if (!isDisplayableProcess(process)) {
                continue;
            }
            ProcessTicks ticks = new ProcessTicks(
                    process.getKernelTime(),
                    process.getUserTime(),
                    process.getUpTime(),
                    now);
            current.put(process.getProcessID(), ticks);
            ProcessTicks previousTicks = previous.get(process.getProcessID());
            double cpuPercent = previousTicks == null
                    ? processCpuPercent(0L, 0L, 0L,
                    ticks.kernelMillis(), ticks.userMillis(), ticks.upTimeMillis(), now, cpuCount)
                    : processCpuPercent(previousTicks.sampledAtMillis(),
                    previousTicks.kernelMillis(), previousTicks.userMillis(),
                    ticks.kernelMillis(), ticks.userMillis(), ticks.upTimeMillis(), now, cpuCount);
            long residentMemory = Math.max(0L, process.getResidentMemory());
            double memoryPercent = totalMemory > 0
                    ? round((double) residentMemory / totalMemory * 100D)
                    : 0D;
            samples.add(new ProcessSample(
                    process.getProcessID(),
                    process.getName(),
                    process.getUser(),
                    process.getState().name(),
                    cpuPercent,
                    memoryPercent,
                    residentMemory,
                    process.getVirtualSize(),
                    process.getThreadCount(),
                    process.getStartTime()));
        }
        this.previousProcessTicks = current;
        samples.sort(Comparator.comparingDouble(ProcessSample::cpuUsagePercent).reversed());
        List<ProcessSample> ranked = samples.size() <= TOP_PROCESS_CACHE_LIMIT
                ? samples
                : new ArrayList<>(samples.subList(0, TOP_PROCESS_CACHE_LIMIT));
        return List.copyOf(ranked);
    }

    private boolean isDisplayableProcess(OSProcess process) {
        if (process.getProcessID() == 0) {
            return false;
        }
        String processName = process.getName();
        if (processName == null) {
            return true;
        }
        String normalizedName = processName.strip();
        return !"Idle".equalsIgnoreCase(normalizedName)
                && !"System Idle Process".equalsIgnoreCase(normalizedName);
    }

    /**
     * 计算进程 CPU 使用率（%）。
     *
     * <p>优先使用两次采样的 tick 差值除以实际采样间隔；首次见到的进程回退到
     * 累计口径（内核+用户时间 / 已运行时间），与 OSHI 的 cumulative 语义一致。</p>
     *
     * @param previousSampledAtMillis 上一次采样时间戳，首次采样传 0
     * @param previousKernelMillis    上一次内核态耗时（毫秒）
     * @param previousUserMillis      上一次用户态耗时（毫秒）
     * @param kernelMillis            本次内核态耗时（毫秒）
     * @param userMillis              本次用户态耗时（毫秒）
     * @param upTimeMillis            进程已运行时长（毫秒）
     * @param nowMillis               本次采样时间戳（毫秒）
     * @param cpuCount                逻辑处理器数
     * @return 0~100 的进程 CPU 使用率
     */
    static double processCpuPercent(
            long previousSampledAtMillis,
            long previousKernelMillis,
            long previousUserMillis,
            long kernelMillis,
            long userMillis,
            long upTimeMillis,
            long nowMillis,
            int cpuCount) {
        double load;
        if (previousSampledAtMillis > 0L && nowMillis > previousSampledAtMillis) {
            long elapsedMillis = nowMillis - previousSampledAtMillis;
            long tickDeltaMillis = Math.max(0L,
                    (kernelMillis - previousKernelMillis) + (userMillis - previousUserMillis));
            load = (double) tickDeltaMillis / elapsedMillis;
        } else if (upTimeMillis > 0L) {
            load = (double) (kernelMillis + userMillis) / upTimeMillis;
        } else {
            return 0D;
        }
        if (!Double.isFinite(load) || load <= 0D) {
            return 0D;
        }
        return round(Math.min(100D, load * 100D / Math.max(1, cpuCount)));
    }

    private static <T> boolean isFresh(Snapshot<T> snapshot, long now) {
        return snapshot != null && now < snapshot.expiresAtMillis();
    }

    private static double round(double value) {
        return Math.round(value * 100D) / 100D;
    }

    /**
     * 进程采样结果，字段在采样时提取，不保留 OSHI 原生对象引用。
     */
    public record ProcessSample(
            int pid,
            String name,
            String user,
            String state,
            double cpuUsagePercent,
            double memoryUsagePercent,
            long residentSetSize,
            long virtualSize,
            int threadCount,
            long startTime) {
    }

    private record ProcessTicks(
            long kernelMillis,
            long userMillis,
            long upTimeMillis,
            long sampledAtMillis) {
    }

    private record Snapshot<T>(long expiresAtMillis, T value) {
    }
}
