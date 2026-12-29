-- 公告状态体系升级：草稿/未发布/已发布/已过期/已撤回；定时发布支持起止时间
-- 语义：普通公告默认草稿，点击发布后进入已发布；
--       定时公告保存后进入未发布（等待中），到达开始时间自动发布，到达结束时间自动过期；
--       手动撤回进入已撤回，接收者不再可见。

ALTER TABLE `system_notification`
  ADD COLUMN `publish_end_time` datetime DEFAULT NULL COMMENT '定时发布结束时间；到达后公告自动过期' AFTER `publish_time`;

ALTER TABLE `system_notification`
  MODIFY COLUMN `status` int NOT NULL DEFAULT 1 COMMENT '状态：0=草稿，1=已发布，2=已撤回，3=未发布（定时等待），4=已过期';

-- 状态字典：标签与排序对齐「草稿 → 未发布 → 已发布 → 已过期 → 已撤回」
UPDATE `system_dict_item` i
  JOIN `system_dict_type` t ON i.`dict_type_id` = t.`id`
SET i.`label_zh_cn` = CASE i.`value`
        WHEN '0' THEN '草稿'
        WHEN '1' THEN '已发布'
        WHEN '2' THEN '已撤回'
        WHEN '3' THEN '未发布'
        ELSE i.`label_zh_cn`
    END,
    i.`label_en` = CASE i.`value`
        WHEN '0' THEN 'Draft'
        WHEN '1' THEN 'Published'
        WHEN '2' THEN 'Withdrawn'
        WHEN '3' THEN 'Unpublished'
        ELSE i.`label_en`
    END,
    i.`sort` = CASE i.`value`
        WHEN '0' THEN 0
        WHEN '3' THEN 1
        WHEN '1' THEN 2
        WHEN '4' THEN 3
        WHEN '2' THEN 4
        ELSE i.`sort`
    END,
    i.`remark` = CASE i.`value`
        WHEN '2' THEN '手动撤回，接收者不再可见'
        WHEN '3' THEN '定时发布等待中，到达开始时间后自动发布'
        ELSE i.`remark`
    END,
    i.`update_time` = NOW()
WHERE t.`type_code` = 'notification_status'
  AND i.`value` IN ('0', '1', '2', '3');

SET @notification_status_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'notification_status' LIMIT 1);

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @notification_status_type_id, 3, '已过期', 'Expired', '4', 'warning', '#faad14', '已过结束时间，接收者不再看到该公告', 0
WHERE @notification_status_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_status_type_id AND `value` = '4');

-- 定时发布任务描述更新为「发布+过期」
UPDATE `system_job`
SET `remark` = '每分钟扫描：定时公告到开始时间自动发布，已发布公告过结束时间自动过期，可在后台调整参数或停用',
    `update_time` = NOW()
WHERE `handler_name` = 'notificationPublishHandler';
