INSERT INTO `system_job` (`id`, `job_name`, `job_group`, `handler_name`, `job_params`, `cron_expression`, `misfire_policy`, `concurrent`, `status`, `last_run_time`, `next_run_time`, `remark`, `creator`, `create_time`, `updater`, `update_time`)
SELECT 2026070500301, 'OSS 健康检测', 'SYSTEM', 'ossHealthCheckHandler', '{"onlyEnabled":true}', '0 0/5 * * * ?', 3, 0, 1, NULL, NULL, 'OSS 配置健康检测任务模板，默认停用；确认运行时 handler 就绪后可在后台启用', 0, NOW(), 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `system_job` WHERE `handler_name` = 'ossHealthCheckHandler');
