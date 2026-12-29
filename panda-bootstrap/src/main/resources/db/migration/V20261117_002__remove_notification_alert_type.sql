-- 通知类型移除“告警”语义：存量告警通知迁移为公告，并删除通知类型字典中的告警项。

UPDATE `system_notification`
SET `type` = 'ANNOUNCEMENT'
WHERE `type` = 'ALERT';

DELETE FROM `system_dict_item`
WHERE `value` = 'ALERT'
  AND `dict_type_id` IN (
    SELECT `id`
    FROM `system_dict_type`
    WHERE `type_code` = 'notification_type'
  );
