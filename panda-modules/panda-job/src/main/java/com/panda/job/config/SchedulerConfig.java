package com.panda.job.config;

import com.github.kagkarlsson.scheduler.Scheduler;
import com.panda.job.scheduler.DbSystemJobScheduler;
import com.panda.job.scheduler.ScheduledJobRunner;
import com.panda.job.scheduler.SystemJobTaskNames;
import com.github.kagkarlsson.scheduler.task.Task;
import com.github.kagkarlsson.scheduler.task.helper.Tasks;
import com.panda.job.scheduler.ScheduledJobRunner;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;

import java.time.Instant;
import java.util.Optional;

/**
 * db-scheduler 调度插件的自动装配。
 *
 * <p>向 Spring 容器注册：
 * <ul>
 *   <li>周期任务 {@link SystemJobTaskNames#RECURRING}：每个业务任务以 jobId 为实例，
 *       执行完成后依据 {@link ScheduledJobRunner#nextExecutionTime(Long)} 计算下一次触发时间并重排；</li>
 *   <li>一次性任务 {@link SystemJobTaskNames#MANUAL}：用于「手动立即执行」；</li>
 *   <li>任务调度器，供业务层调用。</li>
 * </ul>
 *
 * <p>应用始终装配本配置；若运行环境未启用 db-scheduler，调度操作通过 {@link Scheduler} 的
 * ObjectProvider 惰性获取，由运行层决定可用性。
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
public class SchedulerConfig {

    @Bean
    DbSystemJobScheduler systemJobScheduler(ObjectProvider<Scheduler> schedulerProvider) {
        return new DbSystemJobScheduler(schedulerProvider);
    }

    /**
     * 周期任务定义。任务数据为 jobId，执行完成后按最新 cron 计算下一次触发时间：
     * 若任务已停用/删除/无未来触发时间，则移除该调度实例。
     */
    @Bean
    Task<Long> systemJobRecurringTask(ObjectProvider<ScheduledJobRunner> runnerProvider) {
        return Tasks.custom(SystemJobTaskNames.RECURRING, Long.class)
                .execute((taskInstance, context) -> {
                    Long jobId = taskInstance.getData();
                    ScheduledJobRunner runner = runnerProvider.getObject();
                    try {
                        runner.runScheduled(jobId);
                    } catch (Exception e) {
                        log.error("系统定时任务执行异常，jobId={}", jobId, e);
                    }
                    return (complete, operations) -> {
                        Optional<Instant> next = runner.nextExecutionTime(jobId);
                        if (next.isPresent()) {
                            operations.reschedule(complete, next.get());
                        } else {
                            operations.remove();
                            log.info("系统定时任务已停用或删除，移除调度，jobId={}", jobId);
                        }
                    };
                });
    }

    /**
     * 一次性手动任务定义。执行完成后由 db-scheduler 自动移除该实例。
     */
    @Bean
    Task<Long> systemJobManualTask(ObjectProvider<ScheduledJobRunner> runnerProvider) {
        return Tasks.oneTime(SystemJobTaskNames.MANUAL, Long.class)
                .execute((taskInstance, context) -> {
                    Long jobId = taskInstance.getData();
                    try {
                        runnerProvider.getObject().runManual(jobId);
                    } catch (Exception e) {
                        log.error("系统定时任务手动执行异常，jobId={}", jobId, e);
                    }
                });
    }
}
