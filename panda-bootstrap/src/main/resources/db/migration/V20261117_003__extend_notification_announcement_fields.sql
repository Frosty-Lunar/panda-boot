-- 通知升级为公告管理：草稿/定时发布状态、登录弹窗触达、阅读要求与附件。

ALTER TABLE `system_notification`
  ADD COLUMN `deliver_popup` tinyint(1) NOT NULL DEFAULT 0 COMMENT '触达方式：1=发布后进入系统时登录弹窗提醒' AFTER `link`,
  ADD COLUMN `read_required` tinyint(1) NOT NULL DEFAULT 0 COMMENT '阅读要求：1=需要用户确认已读' AFTER `deliver_popup`,
  ADD COLUMN `attachments` json DEFAULT NULL COMMENT '附件列表 JSON 数组：[{name,url,size}]' AFTER `read_required`,
  ADD COLUMN `publish_time` datetime DEFAULT NULL COMMENT '定时发布时间；status=3 时必填' AFTER `attachments`;

ALTER TABLE `system_notification`
  MODIFY COLUMN `status` int NOT NULL DEFAULT 1 COMMENT '状态：0=草稿，1=已发布，2=已下架，3=定时待发布';

-- 通知状态字典补充「草稿」「定时待发布」（value 与既有项一致存 varchar 数字；
-- 自 V20260801_002 起 system_dict_item 已归一化为仅保留 dict_type_id，不再冗余 type_code）
SET @notification_status_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'notification_status' LIMIT 1);

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @notification_status_type_id, 0, '草稿', 'Draft', '0', 'default', '#8c8c8c', '已保存未发布', 0
WHERE @notification_status_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_status_type_id AND `value` = '0');

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @notification_status_type_id, 3, '定时待发布', 'Scheduled', '3', 'processing', '#1677ff', '到达发布时间后自动发布', 0
WHERE @notification_status_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_status_type_id AND `value` = '3');

-- 定时发布调度任务：每分钟扫描到达发布时间的定时通知并发布推送
INSERT INTO `system_job` (`id`, `job_name`, `job_group`, `handler_name`, `job_params`, `cron_expression`, `misfire_policy`, `concurrent`, `status`, `last_run_time`, `next_run_time`, `remark`, `creator`, `create_time`, `updater`, `update_time`)
SELECT 2026111700301, '通知定时发布', 'SYSTEM', 'notificationPublishHandler', '{}', '0 * * * * ?', 3, 0, 0, NULL, NULL, '每分钟扫描 status=3 且到达发布时间的通知并发布推送，可在后台调整参数或停用', 0, NOW(), 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `system_job` WHERE `handler_name` = 'notificationPublishHandler');
