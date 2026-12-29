package com.panda.system.api.cache;

/** 跨实例系统缓存失效订阅契约。 */
public interface SystemCacheInvalidationApi {

    /** 返回当前产品命名空间下的失效频道。 */
    String getInvalidationChannel();

    /** 消费其他实例发布的缓存失效消息。 */
    void handleInvalidationMessage(String payload);
}
