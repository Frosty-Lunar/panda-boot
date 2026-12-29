package com.panda.log.infrastructure.executor;

import com.panda.log.application.login.LoginLogAsyncWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 登录审计异步写入执行器。
 * <p>
 * 审计写入不能为每个事件无限制创建线程或无限制占用数据库连接；使用有界队列。
 * 队列满载时由提交线程执行任务形成背压，避免静默丢失审计记录；应用停机时等待
 * 已接受任务在限定时间内完成。
 */
@Configuration(proxyBeanMethods = false)
public class LoginLogTaskExecutorConfiguration {

    private static final int CORE_POOL_SIZE = 2;
    private static final int MAX_POOL_SIZE = 4;
    private static final int QUEUE_CAPACITY = 1_000;
    private static final int SHUTDOWN_AWAIT_SECONDS = 10;

    @Bean(name = LoginLogAsyncWriter.TASK_EXECUTOR_BEAN_NAME)
    public ThreadPoolTaskExecutor loginLogTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(CORE_POOL_SIZE);
        executor.setMaxPoolSize(MAX_POOL_SIZE);
        executor.setQueueCapacity(QUEUE_CAPACITY);
        executor.setThreadNamePrefix("login-log-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(SHUTDOWN_AWAIT_SECONDS);
        return executor;
    }
}
