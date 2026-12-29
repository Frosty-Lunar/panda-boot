package com.panda.config;

import com.panda.common.namespace.ProductNamespace;
import com.panda.system.api.config.ProductNamespaceConfigReader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 启动时从 system_config 装载产品命名空间，统一驱动 Redis 各域 key 前缀。
 *
 * <p>必须最先执行（最高优先级 runner）：后续的 Redis 订阅注册等初始化依赖派生前缀。</p>
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class SystemConfigNamespaceInitializer implements ApplicationRunner {

    private final ProductNamespaceConfigReader productNamespaceConfigReader;

    @Override
    public void run(ApplicationArguments args) {
        String configured;
        try {
            // 启动装载直接读库，避免命中上一轮进程遗留的二级缓存旧值。
            configured = productNamespaceConfigReader.findProductNamespace()
                    .orElse(ProductNamespace.DEFAULT);
        } catch (RuntimeException exception) {
            log.warn("读取产品命名空间配置失败，使用默认值: {}", ProductNamespace.DEFAULT, exception);
            configured = ProductNamespace.DEFAULT;
        }
        ProductNamespace.applyConfigured(configured);
        log.info("产品命名空间: {}", ProductNamespace.current());
    }
}
