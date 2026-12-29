package com.panda.framework.cache;

import com.panda.common.constant.CacheConstant;
import com.panda.common.namespace.ProductNamespace;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 系统缓存配置。
 */
@Configuration
@ConfigurationProperties(prefix = "panda.cache")
@Data
public class CacheProperties {

    /**
     * 是否启用本地一级缓存。
     */
    private boolean localEnabled = true;

    /**
     * 未声明专属 L1 TTL 的分区使用的兜底过期时间，单位秒。
     *
     * <p>分区可用 {@link BusinessCacheType#localTtlSeconds()} 覆盖；此值不再是全局统一 TTL。</p>
     */
    private long localTtlSeconds = 300;

    /**
     * 每个业务缓存分区的本地最大条目数。
     */
    private long localMaximumSize = 10_000;

    /**
     * 全局兜底开关：任一分区是否可能启用 L1。
     *
     * <p>单个分区是否真的启用取决于它自己的本地 TTL 是否为正，见
     * {@code LocalBusinessCache#localEnabledFor}。</p>
     */
    public boolean isLocalCacheEnabled() {
        return localEnabled && localTtlSeconds > 0 && localMaximumSize > 0;
    }

    /**
     * 业务缓存 Redis key 前缀：由产品命名空间统一派生（{@code <namespace>:CACHE:}）。
     * 命名空间来自 system_config 的 {@code product.namespace}，不提供单独的前缀配置项。
     */
    public String getKeyPrefix() {
        return CacheConstant.normalizeKeyPrefix(ProductNamespace.current() + ":CACHE");
    }
}
