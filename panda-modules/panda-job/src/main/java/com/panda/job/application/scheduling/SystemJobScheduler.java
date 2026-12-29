package com.panda.job.application.scheduling;

import java.time.Instant;

/** 调度系统任务，不依赖具体调度引擎。 */
public interface SystemJobScheduler {

    void schedule(long jobId, Instant executionTime);

    void unschedule(long jobId);

    /** @return 是否成功提交手动执行任务；调度引擎未启用时返回 false */
    boolean runNow(long jobId);
}
