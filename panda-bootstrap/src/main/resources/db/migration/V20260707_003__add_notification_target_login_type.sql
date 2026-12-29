-- Add target login side support for notifications and seed its display dictionary.
-- Historical notifications default to both so existing admin/user visibility is preserved.

ALTER TABLE `system_notification`
  ADD COLUMN `target_login_type` varchar(20) NOT NULL DEFAULT 'both' COMMENT '目标登录端：admin / user / both；both 表示管理端和用户端均可见' AFTER `target_type`;

UPDATE `system_notification`
SET `target_login_type` = 'both'
WHERE `target_login_type` IS NULL
   OR TRIM(`target_login_type`) = ''
   OR `target_login_type` NOT IN ('admin', 'user', 'both');

ALTER TABLE `system_notification`
  MODIFY `target_login_type` varchar(20) NOT NULL DEFAULT 'both' COMMENT '目标登录端：admin / user / both；both 表示管理端和用户端均可见';

ALTER TABLE `system_notification`
  ADD CONSTRAINT `chk_system_notification_target_login_type` CHECK (`target_login_type` IN ('admin', 'user', 'both'));

CREATE INDEX `idx_system_notification_status_login_created`
  ON `system_notification` (`status`, `target_login_type`, `create_time`);

-- Dictionary type used by notification management forms for target_login_type.
SET @notification_target_login_type_id := (
  SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'notification_target_login_type' LIMIT 1
);
SET @next_dict_type_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_type`);

INSERT INTO `system_dict_type` (`id`, `name_zh_cn`, `name_en`, `type_code`, `status`, `remark`)
SELECT @next_dict_type_id, '通知目标端', 'Notification Target Login Type', 'notification_target_login_type', 0, '通知可见登录端：admin / user / both'
WHERE @notification_target_login_type_id IS NULL;

SET @notification_target_login_type_id := (
  SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'notification_target_login_type' LIMIT 1
);

UPDATE `system_dict_item`
SET `type_code` = 'notification_target_login_type',
    `sort` = 1,
    `label_zh_cn` = '管理端',
    `label_en` = 'Admin',
    `tag_type` = 'processing',
    `color_type` = '#1677ff',
    `remark` = '仅管理端可见',
    `status` = 0
WHERE `dict_type_id` = @notification_target_login_type_id
  AND `value` = 'admin';

SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `type_code`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @notification_target_login_type_id, 'notification_target_login_type', 1, '管理端', 'Admin', 'admin', 'processing', '#1677ff', '仅管理端可见', 0
WHERE NOT EXISTS (
  SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_target_login_type_id AND `value` = 'admin'
);

UPDATE `system_dict_item`
SET `type_code` = 'notification_target_login_type',
    `sort` = 2,
    `label_zh_cn` = '用户端',
    `label_en` = 'User',
    `tag_type` = 'success',
    `color_type` = '#52c41a',
    `remark` = '仅用户端可见',
    `status` = 0
WHERE `dict_type_id` = @notification_target_login_type_id
  AND `value` = 'user';

SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `type_code`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @notification_target_login_type_id, 'notification_target_login_type', 2, '用户端', 'User', 'user', 'success', '#52c41a', '仅用户端可见', 0
WHERE NOT EXISTS (
  SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_target_login_type_id AND `value` = 'user'
);

UPDATE `system_dict_item`
SET `type_code` = 'notification_target_login_type',
    `sort` = 3,
    `label_zh_cn` = '通用',
    `label_en` = 'Both',
    `tag_type` = 'default',
    `color_type` = NULL,
    `remark` = '管理端和用户端均可见',
    `status` = 0
WHERE `dict_type_id` = @notification_target_login_type_id
  AND `value` = 'both';

SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `type_code`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @notification_target_login_type_id, 'notification_target_login_type', 3, '通用', 'Both', 'both', 'default', NULL, '管理端和用户端均可见', 0
WHERE NOT EXISTS (
  SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_target_login_type_id AND `value` = 'both'
);
