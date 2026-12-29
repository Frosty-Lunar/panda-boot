package com.panda.system.domain.vo.monitor;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 系统监控摘要 VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "系统监控摘要VO")
public class SystemMonitorSummaryVO {

    @Schema(description = "最后刷新时间")
    private LocalDateTime lastUpdatedAt;

    @Schema(description = "系统概览")
    private OverviewVO overview;

    @Schema(description = "系统与JVM信息")
    private RuntimeVO runtime;

    @Schema(description = "服务器硬件信息")
    private ServerVO server;

    @Schema(description = "性能指标")
    private PerformanceVO performance;

    @Schema(description = "应用运行指标")
    private ApplicationMetricsVO application;

    @Schema(description = "磁盘与文件系统信息")
    private StorageVO storage;

    @Schema(description = "网络信息")
    private NetworkVO network;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "区块状态基类")
    public static class SectionVO {

        @Schema(description = "区块错误信息")
        private String errorMessage;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "系统概览区块")
    public static class OverviewVO extends SectionVO {

        @Schema(description = "主机名")
        private String hostname;

        @Schema(description = "操作系统名称")
        private String osName;

        @Schema(description = "操作系统版本")
        private String osVersion;

        @Schema(description = "操作系统架构")
        private String osArch;

        @Schema(description = "CPU型号")
        private String cpuModel;

        @Schema(description = "CPU核心数")
        private Integer cpuCores;

        @Schema(description = "CPU使用率")
        private Double cpuUsage;

        @Schema(description = "内存总量(字节)")
        private Long totalMemoryBytes;

        @Schema(description = "已用内存(字节)")
        private Long usedMemoryBytes;

        @Schema(description = "内存使用率")
        private Double memoryUsage;

        @Schema(description = "JVM名称")
        private String jvmName;

        @Schema(description = "JVM版本")
        private String jvmVersion;

        @Schema(description = "JVM已运行时长(毫秒)")
        private Long jvmUptimeMillis;

        @Schema(description = "JVM已用内存(字节)")
        private Long jvmMemoryUsedBytes;

        @Schema(description = "JVM最大内存(字节)")
        private Long jvmMemoryMaxBytes;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "系统与JVM运行区块")
    public static class RuntimeVO extends SectionVO {

        @Schema(description = "操作系统厂商")
        private String manufacturer;

        @Schema(description = "操作系统系列")
        private String family;

        @Schema(description = "操作系统版本")
        private String version;

        @Schema(description = "构建号")
        private String buildNumber;

        @Schema(description = "系统位数")
        private Integer bitness;

        @Schema(description = "进程数")
        private Integer processCount;

        @Schema(description = "线程数")
        private Integer threadCount;

        @Schema(description = "系统启动时间")
        private LocalDateTime bootTime;

        @Schema(description = "系统运行时长(毫秒)")
        private Long uptimeMillis;

        @Schema(description = "JVM名称")
        private String jvmName;

        @Schema(description = "JVM厂商")
        private String jvmVendor;

        @Schema(description = "JVM版本")
        private String jvmVersion;

        @Schema(description = "JVM启动时间")
        private LocalDateTime jvmStartTime;

        @Schema(description = "JVM运行时长(毫秒)")
        private Long jvmUptimeMillis;

        @Schema(description = "JVM内存信息")
        private MemoryVO memory;

        @Schema(description = "JVM系统属性")
        private Map<String, String> properties;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "服务器硬件区块")
    public static class ServerVO extends SectionVO {

        @Schema(description = "CPU信息")
        private CpuVO cpu;

        @Schema(description = "内存信息")
        private MemoryHardwareVO memory;

        @Schema(description = "主板信息")
        private MotherboardVO motherboard;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "性能指标区块")
    public static class PerformanceVO extends SectionVO {

        @Schema(description = "CPU使用率")
        private Double cpuUsage;

        @Schema(description = "内存使用率")
        private Double memoryUsage;

        @Schema(description = "磁盘使用率")
        private Double diskUsage;

        @Schema(description = "1分钟平均负载")
        private Double loadAverage1m;

        @Schema(description = "5分钟平均负载")
        private Double loadAverage5m;

        @Schema(description = "15分钟平均负载")
        private Double loadAverage15m;

        @Schema(description = "采集时间戳")
        private Long timestamp;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "应用运行指标区块")
    public static class ApplicationMetricsVO extends SectionVO {

        @Schema(description = "进程运行时长(毫秒)")
        private Long processUptimeMillis;

        @Schema(description = "进程CPU使用率")
        private Double processCpuUsage;

        @Schema(description = "系统CPU使用率")
        private Double systemCpuUsage;

        @Schema(description = "JVM堆内存使用率")
        private Double jvmHeapUsage;

        @Schema(description = "JVM堆内存已用(字节)")
        private Long jvmHeapUsedBytes;

        @Schema(description = "JVM堆内存最大(字节)")
        private Long jvmHeapMaxBytes;

        @Schema(description = "JVM非堆内存已用(字节)")
        private Long jvmNonHeapUsedBytes;

        @Schema(description = "JVM非堆内存最大(字节)")
        private Long jvmNonHeapMaxBytes;

        @Schema(description = "JVM实时线程数")
        private Double jvmThreadLiveCount;

        @Schema(description = "JVM守护线程数")
        private Double jvmThreadDaemonCount;

        @Schema(description = "HTTP请求总数")
        private Double httpRequestCount;

        @Schema(description = "HTTP 5xx请求数")
        private Double httpErrorCount;

        @Schema(description = "HTTP平均耗时(毫秒)")
        private Double httpAvgDurationMillis;

        @Schema(description = "HTTP最大耗时(毫秒)")
        private Double httpMaxDurationMillis;
    }


    @Data
    @EqualsAndHashCode(callSuper = true)
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "磁盘与文件系统区块")
    public static class StorageVO extends SectionVO {

        @Schema(description = "磁盘设备列表")
        private List<DiskDeviceVO> disks = new ArrayList<>();

        @Schema(description = "文件系统列表")
        private List<FileSystemVO> fileSystems = new ArrayList<>();

        @Schema(description = "文件系统总容量(字节)")
        private Long totalBytes;

        @Schema(description = "文件系统已用容量(字节)")
        private Long usedBytes;

        @Schema(description = "文件系统空闲容量(字节)")
        private Long freeBytes;

        @Schema(description = "文件系统使用率")
        private Double usage;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "网络区块")
    public static class NetworkVO extends SectionVO {

        @Schema(description = "网络接口列表")
        private List<NetworkInterfaceVO> interfaces = new ArrayList<>();
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "JVM内存信息")
    public static class MemoryVO {

        @Schema(description = "堆内存已用(字节)")
        private Long heapUsed;

        @Schema(description = "堆内存最大(字节)")
        private Long heapMax;

        @Schema(description = "堆内存已提交(字节)")
        private Long heapCommitted;

        @Schema(description = "非堆内存已用(字节)")
        private Long nonHeapUsed;

        @Schema(description = "非堆内存最大(字节)")
        private Long nonHeapMax;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "CPU信息")
    public static class CpuVO {

        @Schema(description = "CPU名称")
        private String name;

        @Schema(description = "CPU厂商")
        private String vendor;

        @Schema(description = "CPU家族")
        private String family;

        @Schema(description = "CPU型号")
        private String model;

        @Schema(description = "逻辑处理器数")
        private Integer logicalProcessors;

        @Schema(description = "物理处理器数")
        private Integer physicalProcessors;

        @Schema(description = "最大频率(Hz)")
        private Long maxFreq;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "硬件内存信息")
    public static class MemoryHardwareVO {

        @Schema(description = "总内存(字节)")
        private Long total;

        @Schema(description = "可用内存(字节)")
        private Long available;

        @Schema(description = "交换区总量(字节)")
        private Long swapTotal;

        @Schema(description = "交换区已用(字节)")
        private Long swapUsed;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "主板信息")
    public static class MotherboardVO {

        @Schema(description = "厂商")
        private String manufacturer;

        @Schema(description = "型号")
        private String model;

        @Schema(description = "序列号")
        private String serialNumber;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "磁盘设备")
    public static class DiskDeviceVO {

        @Schema(description = "磁盘名称")
        private String name;

        @Schema(description = "磁盘型号")
        private String model;

        @Schema(description = "磁盘序列号")
        private String serial;

        @Schema(description = "磁盘容量(字节)")
        private Long size;

        @Schema(description = "读取次数")
        private Long reads;

        @Schema(description = "写入次数")
        private Long writes;

        @Schema(description = "读取字节数")
        private Long readBytes;

        @Schema(description = "写入字节数")
        private Long writeBytes;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "文件系统")
    public static class FileSystemVO {

        @Schema(description = "文件系统名称")
        private String name;

        @Schema(description = "文件系统类型")
        private String type;

        @Schema(description = "挂载点")
        private String mount;

        @Schema(description = "总容量(字节)")
        private Long totalSpace;

        @Schema(description = "可用容量(字节)")
        private Long usableSpace;

        @Schema(description = "空闲容量(字节)")
        private Long freeSpace;

        @Schema(description = "使用率")
        private Double usage;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "网络接口")
    public static class NetworkInterfaceVO {

        @Schema(description = "接口名称")
        private String name;

        @Schema(description = "显示名称")
        private String displayName;

        @Schema(description = "MAC地址")
        private String macAddr;

        @Schema(description = "MTU")
        private Integer mtu;

        @Schema(description = "速率")
        private Long speed;

        @Schema(description = "接收字节数")
        private Long bytesRecv;

        @Schema(description = "发送字节数")
        private Long bytesSent;

        @Schema(description = "接收包数")
        private Long packetsRecv;

        @Schema(description = "发送包数")
        private Long packetsSent;

        @Schema(description = "接收错误数")
        private Long inErrors;

        @Schema(description = "发送错误数")
        private Long outErrors;

        @Schema(description = "IPv4地址")
        private List<String> ipv4 = new ArrayList<>();

        @Schema(description = "IPv6地址")
        private List<String> ipv6 = new ArrayList<>();
    }
}
