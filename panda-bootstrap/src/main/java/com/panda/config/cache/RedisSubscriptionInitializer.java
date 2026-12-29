package com.panda.config.cache;

import com.panda.security.auth.AuthenticationRevocationCoordinator;
import com.panda.system.api.cache.SystemCacheInvalidationApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 命名空间装载完成后注册 Redis 订阅并启动监听容器。
 *
 * <p>订阅主题由产品命名空间派生；若在 Bean 创建期注册会捕获装载前的默认前缀，
 * 与按调用时计算前缀的发布端产生分叉，因此顺延到 application runner 阶段。</p>
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class RedisSubscriptionInitializer implements ApplicationRunner {

    private final RedisMessageListenerContainer cacheInvalidationListenerContainer;
    private final SystemCacheInvalidationApi systemCacheInvalidationApi;
    private final AuthenticationRevocationCoordinator authenticationRevocationCoordinator;

    @Override
    public void run(ApplicationArguments args) {
        RedisMessageListenerContainer container = cacheInvalidationListenerContainer;
        container.addMessageListener(
                (message, pattern) -> systemCacheInvalidationApi.handleInvalidationMessage(
                        new String(message.getBody(), StandardCharsets.UTF_8)
                ),
                new ChannelTopic(systemCacheInvalidationApi.getInvalidationChannel())
        );
        container.addMessageListener(
                (message, pattern) -> authenticationRevocationCoordinator.handleMessage(
                        new String(message.getBody(), StandardCharsets.UTF_8)
                ),
                new ChannelTopic(authenticationRevocationCoordinator.getRevocationChannel())
        );
        container.start();
        log.info("业务缓存失效与认证撤销监听已启用");
    }
}
