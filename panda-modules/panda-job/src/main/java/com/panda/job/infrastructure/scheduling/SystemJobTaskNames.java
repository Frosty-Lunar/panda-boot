package com.panda.job.infrastructure.scheduling;

/**
 * db-scheduler 任务名常量。
 *
 * <p>任务名会随每次执行持久化到 {@code scheduled_tasks.task_name}，一旦上线不可随意更改，
 * 否则已持久化的执行记录将变为「未解析任务」（unresolved task）而被忽略/清理。
 */
public final class SystemJobTaskNames {

    /** 周期任务：每个业务任务以 jobId 作为实例 id。 */
    public static final String RECURRING = "system-job";

    /** 一次性手动任务：用于「手动立即执行」，实例 id 每次唯一。 */
    public static final String MANUAL = "system-job-manual";

    private SystemJobTaskNames() {
    }
}
