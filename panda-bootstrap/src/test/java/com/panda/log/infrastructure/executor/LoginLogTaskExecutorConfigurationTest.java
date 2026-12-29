package com.panda.log.infrastructure.executor;

import com.panda.log.infrastructure.executor.LoginLogTaskExecutorConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class LoginLogTaskExecutorConfigurationTest {

    @Test
    void configuresBoundedExecutorWithCallerRunsBackpressureAndGracefulShutdown() {
        ThreadPoolTaskExecutor executor = new LoginLogTaskExecutorConfiguration().loginLogTaskExecutor();
        executor.initialize();
        try {
            assertEquals("login-log-", executor.getThreadNamePrefix());
            assertEquals(2, executor.getCorePoolSize());
            assertEquals(4, executor.getMaxPoolSize());
            assertEquals(1_000, executor.getQueueCapacity());
            assertInstanceOf(ThreadPoolExecutor.CallerRunsPolicy.class,
                    executor.getThreadPoolExecutor().getRejectedExecutionHandler());
        } finally {
            executor.shutdown();
        }
    }
}
