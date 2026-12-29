package com.panda.job.infrastructure.scheduling;

import com.github.kagkarlsson.scheduler.Scheduler;
import com.github.kagkarlsson.scheduler.SchedulerClient;
import com.github.kagkarlsson.scheduler.exceptions.TaskInstanceCurrentlyExecutingException;
import com.github.kagkarlsson.scheduler.exceptions.TaskInstanceNotFoundException;
import com.github.kagkarlsson.scheduler.task.TaskInstance;
import com.github.kagkarlsson.scheduler.task.TaskInstanceId;
import com.panda.job.application.scheduling.SystemJobScheduler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Instant;
import java.util.UUID;

/**
 * 基于 db-scheduler 的任务调度器。
 *
 * <p>通过 {@link ObjectProvider} 懒获取 {@link Scheduler}，以打破
 * {@code Scheduler -> Task -> ScheduledJobRunner -> SystemJobService -> SystemJobScheduler}
 * 之间的构造期循环依赖；同时当 db-scheduler 被禁用（无 Scheduler Bean）时周期注册/取消保持空操作，手动执行明确返回不可用。
 */
@Slf4j
public class DbSystemJobScheduler implements SystemJobScheduler {

    private final ObjectProvider<Scheduler> schedulerProvider;

    public DbSystemJobScheduler(ObjectProvider<Scheduler> schedulerProvider) {
        this.schedulerProvider = schedulerProvider;
    }

    public boolean isAvailable() {
        return schedulerProvider.getIfAvailable() != null;
    }

    @Override
    public void schedule(long jobId, Instant executionTime) {
        Scheduler scheduler = schedulerProvider.getIfAvailable();
        if (scheduler == null) {
            log.debug("db-scheduler 未启用，跳过任务调度，jobId={}", jobId);
            return;
        }
        try {
            scheduler.schedule(
                    new TaskInstance<>(SystemJobTaskNames.RECURRING, String.valueOf(jobId), jobId),
                    executionTime,
                    SchedulerClient.ScheduleOptions.WHEN_EXISTS_RESCHEDULE);
        } catch (TaskInstanceCurrentlyExecutingException e) {
            log.warn("定时任务正在执行，跳过本次调度更新，将在本轮执行完成后按最新计划重排，jobId={}", jobId);
        }
    }

    @Override
    public void unschedule(long jobId) {
        Scheduler scheduler = schedulerProvider.getIfAvailable();
        if (scheduler == null) {
            return;
        }
        try {
            scheduler.cancel(TaskInstanceId.of(SystemJobTaskNames.RECURRING, String.valueOf(jobId)));
        } catch (TaskInstanceNotFoundException e) {
            // 任务未被调度，忽略
        } catch (TaskInstanceCurrentlyExecutingException e) {
            log.warn("定时任务正在执行，无法取消调度，jobId={}", jobId);
        }
    }

    @Override
    public boolean runNow(long jobId) {
        Scheduler scheduler = schedulerProvider.getIfAvailable();
        if (scheduler == null) {
            log.warn("db-scheduler 未启用，无法手动执行任务，jobId={}", jobId);
            return false;
        }
        String instanceId = jobId + "-" + UUID.randomUUID();
        scheduler.schedule(new TaskInstance<>(SystemJobTaskNames.MANUAL, instanceId, jobId), Instant.now());
        scheduler.triggerCheckForDueExecutions();
        return true;
    }
}
