-- 修复迁移：确保通知状态字典完整启用五个状态（0=草稿 / 3=未发布 / 1=已发布 / 4=已过期 / 2=已撤回），
-- 与 V20261117_007 的状态体系对齐；同时补齐历史缺失项与停用项。

UPDATE `system_dict_item` i
  JOIN `system_dict_type` t ON i.`dict_type_id` = t.`id`
SET i.`label_zh_cn` = CASE i.`value`
        WHEN '0' THEN '草稿'
        WHEN '1' THEN '已发布'
        WHEN '2' THEN '已撤回'
        WHEN '3' THEN '未发布'
        WHEN '4' THEN '已过期'
        ELSE i.`label_zh_cn`
    END,
    i.`label_en` = CASE i.`value`
        WHEN '0' THEN 'Draft'
        WHEN '1' THEN 'Published'
        WHEN '2' THEN 'Withdrawn'
        WHEN '3' THEN 'Unpublished'
        WHEN '4' THEN 'Expired'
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
        WHEN '4' THEN '已过结束时间，接收者不再看到该公告'
        ELSE i.`remark`
    END,
    i.`status` = 0,
    i.`update_time` = NOW()
WHERE t.`type_code` = 'notification_status'
  AND i.`value` IN ('0', '1', '2', '3', '4');

SET @notification_status_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'notification_status' LIMIT 1);

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @notification_status_type_id, 0, '草稿', 'Draft', '0', 'default', '#8c8c8c', '已保存未发布', 0
WHERE @notification_status_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_status_type_id AND `value` = '0');

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @notification_status_type_id, 2, '已发布', 'Published', '1', 'success', '#52c41a', '接收者可见', 0
WHERE @notification_status_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_status_type_id AND `value` = '1');

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @notification_status_type_id, 4, '已撤回', 'Withdrawn', '2', 'default', '#8c8c8c', '手动撤回，接收者不再可见', 0
WHERE @notification_status_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_status_type_id AND `value` = '2');

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @notification_status_type_id, 1, '未发布', 'Unpublished', '3', 'processing', '#1677ff', '定时发布等待中，到达开始时间后自动发布', 0
WHERE @notification_status_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_status_type_id AND `value` = '3');

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @notification_status_type_id, 3, '已过期', 'Expired', '4', 'warning', '#faad14', '已过结束时间，接收者不再看到该公告', 0
WHERE @notification_status_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_status_type_id AND `value` = '4');
