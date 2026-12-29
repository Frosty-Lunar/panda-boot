-- 定时任务执行日志增加触发来源：区分计划调度与手动立即执行
ALTER TABLE `system_job_log`
    ADD COLUMN `trigger_type` TINYINT NOT NULL DEFAULT 0 COMMENT '触发类型：0=计划调度，1=手动立即执行' AFTER `status`;
