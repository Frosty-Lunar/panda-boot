-- =============================================================================
-- 通知「类型」维度下线：统一为公告管理
--
-- 背景：通知管理的业务语义已收敛为「公告」，管理端表单不再提供类型选择，
--       个人端通知中心也不再用「公告 / 业务」做通道筛选。
--       继续保留 type 列与 notification_type 字典只会带来读写两端的名义字段。
--
-- 处理：
--   1. 存量数据按公告归一（兼容历史 BUSINESS 值），避免列删除后业务含义丢失；
--   2. 删除 system_notification.type 列（如存在）；
--   3. 清理 notification_type 字典项与字典类型（如存在）。
--
-- 说明：脚本用 information_schema 判存，重复执行安全（幂等）。
-- =============================================================================

-- 1) 存量归一：历史「业务」通知并入公告语义
SET @has_type := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'system_notification'
    AND COLUMN_NAME = 'type'
);
SET @ddl_normalize := IF(@has_type > 0,
  'UPDATE `system_notification` SET `type` = ''ANNOUNCEMENT'' WHERE `type` IS NULL OR `type` <> ''ANNOUNCEMENT''',
  'DO 0');
PREPARE normalize_type FROM @ddl_normalize;
EXECUTE normalize_type;
DEALLOCATE PREPARE normalize_type;

-- 2) 删除 type 列
SET @ddl_drop_type := IF(@has_type > 0,
  'ALTER TABLE `system_notification` DROP COLUMN `type`',
  'DO 0');
PREPARE drop_type FROM @ddl_drop_type;
EXECUTE drop_type;
DEALLOCATE PREPARE drop_type;

-- 3) 清理通知类型字典（先删项，再删类型，避免外键约束阻挡）
DELETE i
FROM `system_dict_item` i
JOIN `system_dict_type` t ON t.`id` = i.`dict_type_id`
WHERE t.`type_code` = 'notification_type';

DELETE FROM `system_dict_type` WHERE `type_code` = 'notification_type';
