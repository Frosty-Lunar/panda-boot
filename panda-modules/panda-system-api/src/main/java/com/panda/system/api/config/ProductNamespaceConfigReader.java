package com.panda.system.api.config;

import java.util.Optional;

/** 启动时读取产品命名空间配置。 */
public interface ProductNamespaceConfigReader {

    /** 直接从数据源读取配置，不经过缓存；未配置时返回空值。 */
    Optional<String> findProductNamespace();
}
