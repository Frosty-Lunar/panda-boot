ALTER TABLE `system_oss_config`
  ADD COLUMN `local_root_path` VARCHAR(1024) NULL COMMENT '本地磁盘受控根目录，仅 LOCAL_FILESYSTEM 使用' AFTER `path_style_access_enabled`,
  ADD COLUMN `active` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否为唯一活动存储：0=否，1=是' AFTER `status`,
  ADD COLUMN `active_slot` TINYINT GENERATED ALWAYS AS (CASE WHEN `active` = 1 THEN 1 ELSE NULL END) STORED COMMENT '唯一活动存储约束槽位' AFTER `active`,
  MODIFY COLUMN `storage_type` VARCHAR(32) NOT NULL DEFAULT 'S3_COMPATIBLE' COMMENT '存储类型：S3_COMPATIBLE、LOCAL_FILESYSTEM',
  MODIFY COLUMN `endpoint` VARCHAR(255) NULL COMMENT 'S3 兼容 endpoint',
  MODIFY COLUMN `region` VARCHAR(64) NULL COMMENT 'S3 签名区域',
  MODIFY COLUMN `access_key_id` VARCHAR(255) NULL COMMENT 'S3 Access Key ID',
  MODIFY COLUMN `access_key_secret` VARCHAR(1024) NULL COMMENT 'S3 Access Key Secret，不通过 API 回显',
  MODIFY COLUMN `bucket_name` VARCHAR(128) NULL COMMENT 'S3 存储桶名称',
  MODIFY COLUMN `public_base_url` VARCHAR(512) NULL COMMENT 'S3 公开访问基础地址',
  MODIFY COLUMN `path_style_access_enabled` TINYINT(1) NULL COMMENT 'S3 path-style 访问：0=否，1=是',
  MODIFY COLUMN `path_prefix` VARCHAR(255) NULL COMMENT 'S3 文件路径前缀',
  ADD UNIQUE KEY `uk_system_oss_config_active_slot` (`active_slot`),
  ADD CONSTRAINT `chk_system_oss_config_active_enabled`
    CHECK (`active` = 0 OR `status` = 0);

SET @oss_menu_id := COALESCE((
  SELECT `id`
  FROM `system_menu`
  WHERE `path` = 'oss-config' AND `type` = 2
  ORDER BY `id`
  LIMIT 1
), 2026070500201);

UPDATE `system_menu`
SET `title_zh_cn` = '存储配置',
    `title_en` = 'Storage Config',
    `update_time` = NOW()
WHERE `id` = @oss_menu_id;

SET @storage_activate_menu_id := 2026080900401;

INSERT INTO `system_menu` (
  `id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`,
  `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`,
  `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`,
  `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`
)
SELECT
  @storage_activate_menu_id, 'SystemStorageActivate', '设为活动存储', 'Activate Storage',
  'system:oss-config:activate', 3, 80, @oss_menu_id,
  '', NULL, NULL, NULL, 0, 0, 0, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE @oss_menu_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM `system_menu` WHERE `permission` = 'system:oss-config:activate'
  );

SET @storage_activate_menu_id := COALESCE((
  SELECT `id`
  FROM `system_menu`
  WHERE `permission` = 'system:oss-config:activate'
  ORDER BY `id`
  LIMIT 1
), @storage_activate_menu_id);

-- Activation changes the global upload target; do not inherit this permission from page access.
INSERT INTO `system_role_menu` (`id`, `role_id`, `menu_id`)
SELECT seed.`next_id` + ROW_NUMBER() OVER (ORDER BY missing.`role_id`) - 1,
       missing.`role_id`,
       @storage_activate_menu_id
FROM (
  SELECT role.`id` AS `role_id`
  FROM `system_role` role
  LEFT JOIN `system_role_menu` existing
    ON existing.`role_id` = role.`id`
   AND existing.`menu_id` = @storage_activate_menu_id
  WHERE role.`code` = 'SUPER_ADMIN'
    AND existing.`id` IS NULL
) missing
CROSS JOIN (
  SELECT COALESCE(MAX(`id`), 0) + 1 AS `next_id`
  FROM `system_role_menu`
) seed
WHERE @storage_activate_menu_id IS NOT NULL;
