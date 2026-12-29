-- 定时任务日志清理任务：使用系统自身调度能力治理 system_job_log 表增长，默认每日 03:30 执行，保留 90 天
INSERT INTO `system_job` (`id`, `job_name`, `job_group`, `handler_name`, `job_params`, `cron_expression`, `misfire_policy`, `concurrent`, `status`, `last_run_time`, `next_run_time`, `remark`, `creator`, `create_time`, `updater`, `update_time`)
SELECT 2026110100301, '定时任务日志清理', 'SYSTEM', 'jobLogCleanHandler', '{"retainDays":90}', '0 30 3 * * ?', 3, 0, 0, NULL, NULL, '定时任务执行日志保留期清理，默认保留 90 天，可在后台调整参数或停用', 0, NOW(), 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `system_job` WHERE `handler_name` = 'jobLogCleanHandler');
