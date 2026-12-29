package com.panda.system.domain.vo.monitor;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 系统进程 VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "系统进程VO")
public class SystemProcessVO {

    @Schema(description = "进程ID")
    private int pid;

    @Schema(description = "进程名称")
    private String name;

    @Schema(description = "用户")
    private String user;

    @Schema(description = "状态")
    private String state;

    @Schema(description = "CPU使用率(%)")
    private double cpuUsage;

    @Schema(description = "内存使用率(%)")
    private double memoryUsage;

    @Schema(description = "已用内存(bytes)")
    private long residentSetSize;

    @Schema(description = "虚拟内存(bytes)")
    private long virtualSize;

    @Schema(description = "线程数")
    private int threadCount;

    @Schema(description = "启动时间")
    private long startTime;
}
