-- =============================================================================
-- 通知「展示方式」由单选升级为多选投递渠道
--
-- 背景：deliver_popup 是单值枚举（0=公告栏/1=登录弹窗/2=顶部横幅/3=置顶），
--       一条公告只能占一个展示位，无法「公告栏 + 置顶」并存，
--       这也是「登录弹窗 / 顶部横幅 / 置顶」长期没有实现逻辑的根因。
--
-- 方案：改为逗号分隔的渠道集合 deliver_channels，与同表 remind_channels 约定一致，
--       一条公告可同时投递到多个展示面（BOARD 恒应包含）。
--
-- 迁移映射：0 → BOARD；1 → BOARD,POPUP；2 → BOARD,BANNER；3 → BOARD,PINNED
-- =============================================================================

SET @has_channels := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'system_notification'
    AND COLUMN_NAME = 'deliver_channels'
);
SET @ddl_add := IF(@has_channels = 0,
  'ALTER TABLE `system_notification` ADD COLUMN `deliver_channels` varchar(64) NOT NULL DEFAULT ''BOARD'' COMMENT ''展示渠道：BOARD=公告栏，POPUP=登录弹窗，BANNER=顶部横幅，PINNED=置顶；逗号分隔'' AFTER `link`',
  'DO 0');
PREPARE add_channels FROM @ddl_add;
EXECUTE add_channels;
DEALLOCATE PREPARE add_channels;

-- 存量回填：仅在首次迁移时执行（旧列存在才映射），避免重复覆盖人工调整后的多选值
SET @has_popup := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'system_notification'
    AND COLUMN_NAME = 'deliver_popup'
);

SET @ddl_backfill := IF(@has_popup > 0,
  'UPDATE `system_notification` SET `deliver_channels` = CASE
       WHEN `deliver_popup` = 1 THEN ''BOARD,POPUP''
       WHEN `deliver_popup` = 2 THEN ''BOARD,BANNER''
       WHEN `deliver_popup` = 3 THEN ''BOARD,PINNED''
       ELSE ''BOARD''
     END',
  'DO 0');
PREPARE backfill FROM @ddl_backfill;
EXECUTE backfill;
DEALLOCATE PREPARE backfill;

SET @ddl_drop := IF(@has_popup > 0,
  'ALTER TABLE `system_notification` DROP COLUMN `deliver_popup`',
  'DO 0');
PREPARE drop_popup FROM @ddl_drop;
EXECUTE drop_popup;
DEALLOCATE PREPARE drop_popup;

-- 可见性与渠道筛选依赖「包含」匹配，前缀索引即可命中 LIKE '...' 的常见查询
SET @has_index := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'system_notification'
    AND INDEX_NAME = 'idx_notification_channels'
);
SET @ddl_index := IF(@has_index = 0,
  'CREATE INDEX `idx_notification_channels` ON `system_notification` (`status`, `deliver_channels`)',
  'DO 0');
PREPARE add_index FROM @ddl_index;
EXECUTE add_index;
DEALLOCATE PREPARE add_index;
