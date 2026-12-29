-- ============================================================================
-- 用户界面偏好：移除乐观锁（云端为唯一权威、最后一次保存生效），读取走缓存。
-- 预览文档见 SystemUiPreferenceController / UiPreferenceService。
-- 幂等处理：部分环境已手工完成调整时自动跳过。
-- ============================================================================

-- 1) 移除 version 乐观锁：先删引用该列的 CHECK 约束，再删列
SET @has_check := (
  SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'system_user_ui_preference'
    AND CONSTRAINT_NAME = 'chk_ui_preference_version' AND CONSTRAINT_TYPE = 'CHECK'
);
SET @ddl_check := IF(@has_check > 0,
  'ALTER TABLE `system_user_ui_preference` DROP CHECK `chk_ui_preference_version`',
  'DO 0');
PREPARE drop_check FROM @ddl_check;
EXECUTE drop_check;
DEALLOCATE PREPARE drop_check;

SET @has_version := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'system_user_ui_preference'
    AND COLUMN_NAME = 'version'
);
SET @ddl_version := IF(@has_version > 0,
  'ALTER TABLE `system_user_ui_preference` DROP COLUMN `version`',
  'DO 0');
PREPARE drop_version FROM @ddl_version;
EXECUTE drop_version;
DEALLOCATE PREPARE drop_version;

-- 2) app_key 缺省值：偏好按用户单行存储，写入端不再区分应用
SET @appkey_nodefault := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'system_user_ui_preference'
    AND COLUMN_NAME = 'app_key' AND IS_NULLABLE = 'NO' AND COLUMN_DEFAULT IS NULL
);
SET @ddl_appkey := IF(@appkey_nodefault > 0,
  'ALTER TABLE `system_user_ui_preference` MODIFY COLUMN `app_key` VARCHAR(32) NOT NULL DEFAULT '''' COMMENT ''应用标识''',
  'DO 0');
PREPARE fix_appkey FROM @ddl_appkey;
EXECUTE fix_appkey;
DEALLOCATE PREPARE fix_appkey;

-- 3) system_config 补充分组列（系统配置分组功能所需；部分环境可能已手工添加）
SET @has_group := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'system_config' AND COLUMN_NAME = 'config_group'
);
SET @ddl_group := IF(@has_group = 0,
  'ALTER TABLE `system_config` ADD COLUMN `config_group` VARCHAR(64) NOT NULL DEFAULT '''' COMMENT ''配置分组'' AFTER `id`',
  'DO 0');
PREPARE add_group FROM @ddl_group;
EXECUTE add_group;
DEALLOCATE PREPARE add_group;
