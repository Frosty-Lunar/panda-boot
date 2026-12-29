package com.panda.job.scheduler;

import java.time.Instant;
import java.util.Optional;

/**
 * 调度引擎回调业务执行逻辑的 SPI（由业务层 job-admin-core 实现）。
 *
 * <p>调度引擎在任务到期时通过本接口回调业务执行；执行完成后，调度引擎会调用
 * {@link #nextExecutionTime(Long)} 计算下一次执行时间以决定是否继续调度。
 */
public interface ScheduledJobRunner {

    /**
     * 执行一次由调度引擎触发的任务（仅当任务仍处于启用状态时才真正执行）。
     *
     * @param jobId 业务任务主键
     */
    void runScheduled(Long jobId);

    /**
     * 执行一次手动触发的任务（不受任务启停状态限制）。
     *
     * @param jobId 业务任务主键
     */
    void runManual(Long jobId);

    /**
     * 计算任务下一次计划执行时间。
     *
     * @param jobId 业务任务主键
     * @return 下一次执行时间；若任务不存在、已停用或 cron 已无未来触发时间，返回空
     *         （调度引擎据此移除该任务的调度）
     */
    Optional<Instant> nextExecutionTime(Long jobId);
}
