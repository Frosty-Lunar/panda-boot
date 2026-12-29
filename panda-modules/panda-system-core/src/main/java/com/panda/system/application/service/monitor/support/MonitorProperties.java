package com.panda.system.application.service.monitor.support;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 系统监控采集配置。
 *
 * <p>对应 {@code panda.monitor.system.*}，运维可通过配置调整采集超时、
 * 进程采样窗口与宿主指标缓存时长，无需重启即可在下次采集生效。</p>
 */
@Configuration
@ConfigurationProperties(prefix = "panda.monitor.system")
@Data
public class MonitorProperties {

    /**
     * 单次摘要采集的整体超时时间（毫秒），超时区块返回降级数据。
     */
    private long sectionTimeoutMillis = 5_000L;

    /**
     * 宿主硬件清点（磁盘、文件系统、网卡）缓存时长（毫秒）。
     * REST 轮询与 WebSocket 推送共享同一份快照，避免重复原生采样。
     */
    private long hostCacheTtlMillis = 3_000L;

    /**
     * 进程列表采样合并窗口（毫秒），窗口内的重复请求复用同一次快照；
     * 窗口外重新采样，保证 CPU 差值计算的时间基准始终前进。
     */
    private long processMemoMillis = 1_000L;
}
