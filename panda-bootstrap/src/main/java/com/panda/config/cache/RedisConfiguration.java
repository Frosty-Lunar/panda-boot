package com.panda.config.cache;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/**
 * Redis配置类
 */
@Configuration
public class RedisConfiguration {

    /**
     * 订阅主题由产品命名空间派生（启动时从 system_config 装载），
     * 因此容器在此仅完成连接配置；订阅注册与启动统一交由 {@link RedisSubscriptionInitializer}，
     * 避免在 Bean 创建期捕获装载前的默认前缀。
     */
    @Bean
    public RedisMessageListenerContainer cacheInvalidationListenerContainer(RedisConnectionFactory factory) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(factory);
        container.setAutoStartup(false);
        return container;
    }
}
