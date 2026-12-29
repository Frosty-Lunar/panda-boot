-- Preserve uploads during upgrade: if enabled storage configurations already exist
-- but no active target has been selected, choose one deterministically.
-- Empty installations intentionally remain without an active target until an
-- administrator creates, enables, and activates a storage configuration.
SET @initial_active_storage_id := (
  SELECT `id`
  FROM `system_oss_config`
  WHERE `status` = 0
  ORDER BY `priority` ASC, `id` ASC
  LIMIT 1
);

UPDATE `system_oss_config`
SET `active` = 1,
    `update_time` = NOW()
WHERE `id` = @initial_active_storage_id
  AND @initial_active_storage_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1
    FROM (
      SELECT `id`
      FROM `system_oss_config`
      WHERE `active` = 1
      LIMIT 1
    ) existing_active
  );

-- File Center reuses the existing upload API permission. Permission codes are
-- emitted from enabled type=3 menu nodes, so ensure the code has a persisted node.
SET @file_center_menu_id := (
  SELECT `id`
  FROM `system_menu`
  WHERE `type` = 2
    AND (
      (`name` = 'SystemFileCenter' AND `path` = 'file-center')
      OR `component` = 'system/file-center/index'
    )
  ORDER BY `id`
  LIMIT 1
);

SET @file_upload_menu_id := 2026080900105;

INSERT INTO `system_menu` (
  `id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`,
  `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`,
  `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`,
  `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`
)
SELECT
  @file_upload_menu_id, 'SystemFileUpload', '文件上传', 'File Upload',
  'system:file:upload', 3, 30, @file_center_menu_id,
  '', NULL, NULL, NULL, 0, 0, 0, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE @file_center_menu_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM `system_menu` WHERE `permission` = 'system:file:upload'
  );

SET @file_upload_menu_id := COALESCE((
  SELECT `id`
  FROM `system_menu`
  WHERE `permission` = 'system:file:upload'
  ORDER BY `id`
  LIMIT 1
), @file_upload_menu_id);

-- Upload changes external storage state; grant it only to SUPER_ADMIN by default.
INSERT INTO `system_role_menu` (`id`, `role_id`, `menu_id`)
SELECT seed.`next_id` + ROW_NUMBER() OVER (ORDER BY missing.`role_id`) - 1,
       missing.`role_id`,
       @file_upload_menu_id
FROM (
  SELECT role.`id` AS `role_id`
  FROM `system_role` role
  LEFT JOIN `system_role_menu` existing
    ON existing.`role_id` = role.`id`
   AND existing.`menu_id` = @file_upload_menu_id
  WHERE role.`code` = 'SUPER_ADMIN'
    AND existing.`id` IS NULL
) missing
CROSS JOIN (
  SELECT COALESCE(MAX(`id`), 0) + 1 AS `next_id`
  FROM `system_role_menu`
) seed
WHERE @file_upload_menu_id IS NOT NULL;
