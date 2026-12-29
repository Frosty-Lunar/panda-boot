package com.panda.system.application.service.monitor.impl;

import com.panda.system.domain.vo.monitor.SystemMonitorSummaryVO;
import com.panda.system.domain.vo.monitor.SystemProcessVO;
import com.panda.system.application.service.monitor.SystemMonitorService;
import com.panda.system.application.service.monitor.support.ActuatorMetricReader;
import com.panda.system.application.service.monitor.support.MonitorProperties;
import com.panda.system.application.service.monitor.support.OshiMonitorSampler;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.software.os.OSFileStore;
import oshi.software.os.OperatingSystem;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.RuntimeMXBean;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 系统监控服务实现。
 *
 * <p>编排层职责：以分区扇出的方式组装摘要（单区块超时降级、互不拖累），
 * 具体的指标来源由两个协作组件负责：</p>
 * <ul>
 *   <li>{@link ActuatorMetricReader}：Micrometer 运行期指标（CPU/JVM/HTTP），
 *   与 Actuator 端点同源；</li>
 *   <li>{@link OshiMonitorSampler}：OSHI 宿主清点与进程采样，自带 TTL 缓存，
 *   REST 轮询与 WebSocket 推送共享快照。</li>
 * </ul>
 */
@Service
@Slf4j
public class SystemMonitorServiceImpl implements SystemMonitorService {

    private final MonitorProperties monitorProperties;
    private final ActuatorMetricReader metricReader;
    private final OshiMonitorSampler sampler;
    private final ExecutorService sectionExecutor = Executors.newVirtualThreadPerTaskExecutor();

    /**
     * 单元测试便捷构造器：使用默认采集配置。
     */
    public SystemMonitorServiceImpl(MeterRegistry meterRegistry) {
        this(new MonitorProperties(), meterRegistry);
    }

    @Autowired
    public SystemMonitorServiceImpl(MonitorProperties monitorProperties, MeterRegistry meterRegistry) {
        this.monitorProperties = monitorProperties;
        this.metricReader = new ActuatorMetricReader(meterRegistry);
        this.sampler = new OshiMonitorSampler(monitorProperties);
    }

    @PreDestroy
    public void shutdown() {
        this.sectionExecutor.shutdownNow();
    }

    @Override
    public SystemMonitorSummaryVO getSystemSummary() {
        SystemMonitorSummaryVO summary = new SystemMonitorSummaryVO();
        summary.setLastUpdatedAt(LocalDateTime.now());

        OperatingSystem os = this.sampler.operatingSystem();
        HardwareAbstractionLayer hardware = this.sampler.hardware();
        GlobalMemory memory = hardware.getMemory();
        long totalMemory = memory.getTotal();
        long availableMemory = memory.getAvailable();
        double memoryUsage = totalMemory > 0
                ? round((double) (totalMemory - availableMemory) / totalMemory * 100D)
                : 0D;
        Double systemCpuPercent = this.metricReader.gaugePercent("system.cpu.usage");
        double cpuUsage = systemCpuPercent == null ? this.sampler.cpuUsagePercent() : systemCpuPercent;

        long deadlineNanos = this.deadlineNanos();
        var overviewTask = this.sectionExecutor.submit(() -> this.buildOverview(
                os,
                hardware.getProcessor(),
                totalMemory,
                availableMemory,
                memoryUsage,
                cpuUsage));
        var runtimeTask = this.sectionExecutor.submit(() -> this.buildRuntime(os));
        var serverTask = this.sectionExecutor.submit(() -> this.buildServer(hardware));
        var storageTask = this.sectionExecutor.submit(this::buildStorage);
        var networkTask = this.sectionExecutor.submit(this::buildNetwork);
        var applicationTask = this.sectionExecutor.submit(this::buildApplicationMetrics);

        try {
            SystemMonitorSummaryVO.OverviewVO overview = taskResult(overviewTask, this::overviewError, deadlineNanos);
            SystemMonitorSummaryVO.RuntimeVO runtime = taskResult(runtimeTask, this::runtimeError, deadlineNanos);
            SystemMonitorSummaryVO.ServerVO server = taskResult(serverTask, this::serverError, deadlineNanos);
            SystemMonitorSummaryVO.StorageVO storage = taskResult(storageTask, this::storageError, deadlineNanos);
            SystemMonitorSummaryVO.NetworkVO network = taskResult(networkTask, this::networkError, deadlineNanos);
            SystemMonitorSummaryVO.ApplicationMetricsVO application = taskResult(
                    applicationTask, this::applicationMetricsError, deadlineNanos);

            summary.setOverview(overview);
            summary.setRuntime(runtime);
            summary.setServer(server);
            summary.setStorage(storage);
            summary.setNetwork(network);
            summary.setApplication(application);

            double diskUsage = storage.getUsage() == null ? 0D : storage.getUsage();
            summary.setPerformance(this.buildPerformance(os, memoryUsage, diskUsage, cpuUsage));
            return summary;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("获取系统监控信息被中断", e);
        }
    }

    private SystemMonitorSummaryVO.OverviewVO buildOverview(
            OperatingSystem os,
            CentralProcessor processor,
            long totalMemory,
            long availableMemory,
            double memoryUsage,
            double cpuUsage) {
        try {
            MemoryUsage heapUsage = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
            RuntimeMXBean runtimeMX = ManagementFactory.getRuntimeMXBean();
            long usedMemory = totalMemory - availableMemory;

            SystemMonitorSummaryVO.OverviewVO overview = new SystemMonitorSummaryVO.OverviewVO();
            overview.setHostname(this.safeHostName());
            overview.setOsName(os.getFamily());
            overview.setOsVersion(os.getVersionInfo().toString());
            overview.setOsArch(os.getBitness() + "-bit");
            overview.setCpuModel(processor.getProcessorIdentifier().getName());
            overview.setCpuCores(processor.getLogicalProcessorCount());
            overview.setCpuUsage(cpuUsage);
            overview.setTotalMemoryBytes(totalMemory);
            overview.setUsedMemoryBytes(usedMemory);
            overview.setMemoryUsage(memoryUsage);
            overview.setJvmName(runtimeMX.getVmName());
            overview.setJvmVersion(runtimeMX.getVmVersion());
            overview.setJvmUptimeMillis(runtimeMX.getUptime());
            overview.setJvmMemoryUsedBytes(heapUsage.getUsed());
            overview.setJvmMemoryMaxBytes(heapUsage.getMax());
            return overview;
        } catch (Exception e) {
            log.error("获取系统概览失败", e);
            return this.overviewError(e);
        }
    }

    private SystemMonitorSummaryVO.RuntimeVO buildRuntime(OperatingSystem os) {
        try {
            RuntimeMXBean runtimeMX = ManagementFactory.getRuntimeMXBean();
            MemoryMXBean memoryMX = ManagementFactory.getMemoryMXBean();
            MemoryUsage heapUsage = memoryMX.getHeapMemoryUsage();
            MemoryUsage nonHeapUsage = memoryMX.getNonHeapMemoryUsage();

            LocalDateTime bootTime = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(System.currentTimeMillis() - os.getSystemUptime() * 1000),
                    ZoneId.systemDefault());
            LocalDateTime jvmStartTime = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(runtimeMX.getStartTime()),
                    ZoneId.systemDefault());

            LinkedHashMap<String, String> properties = new LinkedHashMap<>();
            properties.put("javaHome", System.getProperty("java.home"));
            properties.put("javaVersion", System.getProperty("java.version"));
            properties.put("javaVendor", System.getProperty("java.vendor"));
            properties.put("osName", System.getProperty("os.name"));
            properties.put("osVersion", System.getProperty("os.version"));
            properties.put("userDir", System.getProperty("user.dir"));
            properties.put("userTimezone", System.getProperty("user.timezone"));

            SystemMonitorSummaryVO.RuntimeVO runtime = new SystemMonitorSummaryVO.RuntimeVO();
            runtime.setManufacturer(os.getManufacturer());
            runtime.setFamily(os.getFamily());
            runtime.setVersion(os.getVersionInfo().toString());
            runtime.setBuildNumber(os.getVersionInfo().getBuildNumber());
            runtime.setBitness(os.getBitness());
            runtime.setProcessCount(os.getProcessCount());
            runtime.setThreadCount(os.getThreadCount());
            runtime.setBootTime(bootTime);
            runtime.setUptimeMillis(os.getSystemUptime() * 1000);
            runtime.setJvmName(runtimeMX.getVmName());
            runtime.setJvmVendor(runtimeMX.getVmVendor());
            runtime.setJvmVersion(runtimeMX.getVmVersion());
            runtime.setJvmStartTime(jvmStartTime);
            runtime.setJvmUptimeMillis(runtimeMX.getUptime());
            runtime.setMemory(new SystemMonitorSummaryVO.MemoryVO(
                    heapUsage.getUsed(),
                    heapUsage.getMax(),
                    heapUsage.getCommitted(),
                    nonHeapUsage.getUsed(),
                    nonHeapUsage.getMax()));
            runtime.setProperties(properties);
            return runtime;
        } catch (Exception e) {
            log.error("获取系统运行信息失败", e);
            return this.runtimeError(e);
        }
    }

    private SystemMonitorSummaryVO.ServerVO buildServer(HardwareAbstractionLayer hardware) {
        try {
            CentralProcessor processor = hardware.getProcessor();
            GlobalMemory memory = hardware.getMemory();

            SystemMonitorSummaryVO.ServerVO server = new SystemMonitorSummaryVO.ServerVO();
            server.setCpu(new SystemMonitorSummaryVO.CpuVO(
                    processor.getProcessorIdentifier().getName(),
                    processor.getProcessorIdentifier().getVendor(),
                    processor.getProcessorIdentifier().getFamily(),
                    processor.getProcessorIdentifier().getModel(),
                    processor.getLogicalProcessorCount(),
                    processor.getPhysicalProcessorCount(),
                    processor.getMaxFreq()));
            server.setMemory(new SystemMonitorSummaryVO.MemoryHardwareVO(
                    memory.getTotal(),
                    memory.getAvailable(),
                    memory.getVirtualMemory().getSwapTotal(),
                    memory.getVirtualMemory().getSwapUsed()));
            server.setMotherboard(new SystemMonitorSummaryVO.MotherboardVO(
                    hardware.getComputerSystem().getManufacturer(),
                    hardware.getComputerSystem().getModel(),
                    hardware.getComputerSystem().getSerialNumber()));
            return server;
        } catch (Exception e) {
            log.error("获取服务器信息失败", e);
            return this.serverError(e);
        }
    }

    private SystemMonitorSummaryVO.StorageVO buildStorage() {
        try {
            List<SystemMonitorSummaryVO.DiskDeviceVO> disks = this.sampler.diskStores().stream()
                    .map(disk -> new SystemMonitorSummaryVO.DiskDeviceVO(
                            disk.getName(),
                            disk.getModel(),
                            disk.getSerial(),
                            disk.getSize(),
                            disk.getReads(),
                            disk.getWrites(),
                            disk.getReadBytes(),
                            disk.getWriteBytes()))
                    .toList();
            FileSystemAggregation aggregation = this.buildFileSystems();

            SystemMonitorSummaryVO.StorageVO storage = new SystemMonitorSummaryVO.StorageVO();
            storage.setDisks(new ArrayList<>(disks));
            storage.setFileSystems(new ArrayList<>(aggregation.fileSystems()));
            storage.setTotalBytes(aggregation.totalBytes());
            storage.setUsedBytes(aggregation.totalBytes() - aggregation.freeBytes());
            storage.setFreeBytes(aggregation.freeBytes());
            storage.setUsage(aggregation.usage());
            if (aggregation.errorMessage() != null) {
                storage.setErrorMessage(aggregation.errorMessage());
            }
            return storage;
        } catch (Exception e) {
            log.error("获取存储信息失败", e);
            return this.storageError(e);
        }
    }

    private FileSystemAggregation buildFileSystems() {
        try {
            List<SystemMonitorSummaryVO.FileSystemVO> fileSystems = this.sampler.fileStores().stream()
                    .map(this::buildFileSystem)
                    .toList();

            long totalBytes = fileSystems.stream()
                    .map(SystemMonitorSummaryVO.FileSystemVO::getTotalSpace)
                    .filter(Objects::nonNull)
                    .mapToLong(Long::longValue)
                    .sum();
            long freeBytes = fileSystems.stream()
                    .map(SystemMonitorSummaryVO.FileSystemVO::getFreeSpace)
                    .filter(Objects::nonNull)
                    .mapToLong(Long::longValue)
                    .sum();
            long usedBytes = totalBytes - freeBytes;
            double usage = totalBytes > 0 ? round((double) usedBytes / totalBytes * 100D) : 0D;

            return new FileSystemAggregation(fileSystems, totalBytes, freeBytes, usage, null);
        } catch (Exception e) {
            log.error("获取文件系统信息失败", e);
            return this.fileSystemAggregationError(e);
        }
    }

    private SystemMonitorSummaryVO.NetworkVO buildNetwork() {
        try {
            List<SystemMonitorSummaryVO.NetworkInterfaceVO> interfaces = this.sampler.networkInterfaces().stream()
                    .filter(net -> net.getBytesRecv() > 0 || net.getBytesSent() > 0)
                    .map(net -> {
                        SystemMonitorSummaryVO.NetworkInterfaceVO item = new SystemMonitorSummaryVO.NetworkInterfaceVO();
                        item.setName(net.getName());
                        item.setDisplayName(net.getDisplayName());
                        item.setMacAddr(net.getMacaddr());
                        item.setMtu((int) net.getMTU());
                        item.setSpeed(net.getSpeed());
                        item.setBytesRecv(net.getBytesRecv());
                        item.setBytesSent(net.getBytesSent());
                        item.setPacketsRecv(net.getPacketsRecv());
                        item.setPacketsSent(net.getPacketsSent());
                        item.setInErrors(net.getInErrors());
                        item.setOutErrors(net.getOutErrors());
                        item.setIpv4(this.safeAddressList(net.getIPv4addr()));
                        item.setIpv6(this.safeAddressList(net.getIPv6addr()));
                        return item;
                    })
                    .toList();

            SystemMonitorSummaryVO.NetworkVO network = new SystemMonitorSummaryVO.NetworkVO();
            network.setInterfaces(new ArrayList<>(interfaces));
            return network;
        } catch (Exception e) {
            log.error("获取网络信息失败", e);
            return this.networkError(e);
        }
    }

    private SystemMonitorSummaryVO.FileSystemVO buildFileSystem(OSFileStore fs) {
        double usage = fs.getTotalSpace() > 0
                ? round((double) (fs.getTotalSpace() - fs.getFreeSpace()) / fs.getTotalSpace() * 100D)
                : 0D;

        return new SystemMonitorSummaryVO.FileSystemVO(
                fs.getName(),
                fs.getType(),
                fs.getMount(),
                fs.getTotalSpace(),
                fs.getUsableSpace(),
                fs.getFreeSpace(),
                usage);
    }

    private SystemMonitorSummaryVO.ApplicationMetricsVO buildApplicationMetrics() {
        try {
            Double processUptimeSeconds = this.metricReader.gaugeValue("process.uptime");
            Double processCpuUsage = this.metricReader.gaugePercent("process.cpu.usage");
            Double systemCpuUsage = this.metricReader.gaugePercent("system.cpu.usage");
            Long heapUsedBytes = this.metricReader.gaugeSumLong("jvm.memory.used", "area", "heap");
            Long heapMaxBytes = this.metricReader.gaugeSumLong("jvm.memory.max", "area", "heap");
            Long nonHeapUsedBytes = this.metricReader.gaugeSumLong("jvm.memory.used", "area", "nonheap");
            Long nonHeapMaxBytes = this.metricReader.gaugeSumLong("jvm.memory.max", "area", "nonheap");
            ActuatorMetricReader.HttpMetrics httpMetrics = this.metricReader.httpMetrics();

            SystemMonitorSummaryVO.ApplicationMetricsVO application = new SystemMonitorSummaryVO.ApplicationMetricsVO();
            application.setProcessUptimeMillis(processUptimeSeconds == null
                    ? null
                    : Math.round(processUptimeSeconds * 1000D));
            application.setProcessCpuUsage(processCpuUsage);
            application.setSystemCpuUsage(systemCpuUsage);
            application.setJvmHeapUsage(heapUsedBytes == null || heapMaxBytes == null || heapMaxBytes <= 0
                    ? null
                    : round((double) heapUsedBytes / heapMaxBytes * 100D));
            application.setJvmHeapUsedBytes(heapUsedBytes);
            application.setJvmHeapMaxBytes(heapMaxBytes);
            application.setJvmNonHeapUsedBytes(nonHeapUsedBytes);
            application.setJvmNonHeapMaxBytes(nonHeapMaxBytes);
            application.setJvmThreadLiveCount(this.metricReader.gaugeValue("jvm.threads.live"));
            application.setJvmThreadDaemonCount(this.metricReader.gaugeValue("jvm.threads.daemon"));
            application.setHttpRequestCount(httpMetrics.requestCount());
            application.setHttpErrorCount(httpMetrics.errorCount());
            application.setHttpAvgDurationMillis(httpMetrics.averageDurationMillis());
            application.setHttpMaxDurationMillis(httpMetrics.maxDurationMillis());
            return application;
        } catch (Exception e) {
            log.error("获取应用运行指标失败", e);
            return this.applicationMetricsError(e);
        }
    }

    private SystemMonitorSummaryVO.PerformanceVO buildPerformance(
            OperatingSystem os,
            double memoryUsage,
            double diskUsage,
            double cpuUsage) {
        try {
            SystemMonitorSummaryVO.PerformanceVO performance = new SystemMonitorSummaryVO.PerformanceVO();
            performance.setCpuUsage(cpuUsage);
            performance.setMemoryUsage(memoryUsage);
            performance.setDiskUsage(diskUsage);
            performance.setTimestamp(System.currentTimeMillis());

            if (isUnixLike(os)) {
                double[] loadAverage = this.sampler.processor().getSystemLoadAverage(3);
                if (loadAverage != null && loadAverage.length >= 3 && loadAverage[0] >= 0) {
                    performance.setLoadAverage1m(round(loadAverage[0]));
                    performance.setLoadAverage5m(round(loadAverage[1]));
                    performance.setLoadAverage15m(round(loadAverage[2]));
                }
            }
            return performance;
        } catch (Exception e) {
            log.error("获取性能指标失败", e);
            SystemMonitorSummaryVO.PerformanceVO performance = new SystemMonitorSummaryVO.PerformanceVO();
            performance.setErrorMessage("获取性能指标失败");
            return performance;
        }
    }

    static <T> T taskResult(Future<? extends T> task,
                            java.util.function.Function<Throwable, T> fallback,
                            long deadlineNanos) throws InterruptedException {
        try {
            long remainingNanos = deadlineNanos - System.nanoTime();
            if (remainingNanos <= 0L) {
                return timeoutFallback(task, fallback, new TimeoutException("系统监控采集超时"));
            }
            return task.get(remainingNanos, TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            return timeoutFallback(task, fallback, e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            return fallback.apply(cause == null ? e : cause);
        } catch (CancellationException e) {
            return fallback.apply(e);
        }
    }

    private long deadlineNanos() {
        return System.nanoTime()
                + TimeUnit.MILLISECONDS.toNanos(Math.max(1L, this.monitorProperties.getSectionTimeoutMillis()));
    }

    private static <T> T timeoutFallback(Future<? extends T> task,
                                         java.util.function.Function<Throwable, T> fallback,
                                         TimeoutException exception) {
        task.cancel(true);
        log.warn("系统监控采集超时，已返回降级数据");
        return fallback.apply(exception);
    }

    private SystemMonitorSummaryVO.OverviewVO overviewError(Throwable e) {
        SystemMonitorSummaryVO.OverviewVO overview = new SystemMonitorSummaryVO.OverviewVO();
        overview.setErrorMessage("获取系统概览失败");
        return overview;
    }

    private SystemMonitorSummaryVO.RuntimeVO runtimeError(Throwable e) {
        SystemMonitorSummaryVO.RuntimeVO runtime = new SystemMonitorSummaryVO.RuntimeVO();
        runtime.setErrorMessage("获取系统运行信息失败");
        return runtime;
    }

    private SystemMonitorSummaryVO.ServerVO serverError(Throwable e) {
        SystemMonitorSummaryVO.ServerVO server = new SystemMonitorSummaryVO.ServerVO();
        server.setErrorMessage("获取服务器信息失败");
        return server;
    }

    private SystemMonitorSummaryVO.StorageVO storageError(Throwable e) {
        SystemMonitorSummaryVO.StorageVO storage = new SystemMonitorSummaryVO.StorageVO();
        storage.setErrorMessage("获取存储信息失败");
        storage.setUsage(0D);
        return storage;
    }

    private FileSystemAggregation fileSystemAggregationError(Throwable e) {
        return new FileSystemAggregation(List.of(), 0L, 0L, 0D, "获取文件系统信息失败");
    }

    private SystemMonitorSummaryVO.NetworkVO networkError(Throwable e) {
        SystemMonitorSummaryVO.NetworkVO network = new SystemMonitorSummaryVO.NetworkVO();
        network.setErrorMessage("获取网络信息失败");
        return network;
    }

    private SystemMonitorSummaryVO.ApplicationMetricsVO applicationMetricsError(Throwable e) {
        SystemMonitorSummaryVO.ApplicationMetricsVO application = new SystemMonitorSummaryVO.ApplicationMetricsVO();
        application.setErrorMessage("获取应用运行指标失败");
        return application;
    }

    private boolean isUnixLike(OperatingSystem os) {
        String family = os.getFamily().toLowerCase();
        return family.contains("unix") || family.contains("linux");
    }

    private String safeHostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            log.warn("获取主机名失败", e);
            return "unknown";
        }
    }

    private List<String> safeAddressList(String[] addresses) {
        if (addresses == null || addresses.length == 0) {
            return new ArrayList<>();
        }
        return Arrays.stream(addresses)
                .filter(address -> address != null && !address.isBlank())
                .toList();
    }

    private static double round(double value) {
        return Math.round(value * 100D) / 100D;
    }

    @Override
    public List<SystemProcessVO> getTopProcesses(int limit) {
        if (limit <= 0) {
            return List.of();
        }
        return this.sampler.sampleProcesses(limit).stream()
                .map(sample -> new SystemProcessVO(
                        sample.pid(),
                        sample.name(),
                        sample.user(),
                        sample.state(),
                        sample.cpuUsagePercent(),
                        sample.memoryUsagePercent(),
                        sample.residentSetSize(),
                        sample.virtualSize(),
                        sample.threadCount(),
                        sample.startTime()))
                .toList();
    }

    private record FileSystemAggregation(
            List<SystemMonitorSummaryVO.FileSystemVO> fileSystems,
            long totalBytes,
            long freeBytes,
            double usage,
            String errorMessage) {
    }
}
