-- Permission codes are emitted only from enabled type=3 nodes.
-- Keep the File Center page as a route node and move its query permission to a child node.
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

UPDATE `system_menu`
SET `permission` = '',
    `update_time` = NOW()
WHERE `id` = @file_center_menu_id
  AND `type` = 2
  AND `permission` = 'system:file-center:query';

SET @file_center_query_id := 2026080900104;

INSERT INTO `system_menu` (
  `id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`,
  `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`,
  `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`,
  `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`
)
SELECT
  @file_center_query_id,
  'SystemFileCenterQuery',
  '文件中心查询',
  'File Center Query',
  'system:file-center:query',
  3,
  1,
  @file_center_menu_id,
  '',
  NULL,
  NULL,
  NULL,
  0,
  0,
  0,
  NULL,
  NULL,
  NULL,
  NULL,
  0,
  NULL,
  NULL,
  0,
  0,
  0,
  NOW(),
  0,
  NOW()
WHERE @file_center_menu_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1
    FROM `system_menu`
    WHERE `permission` = 'system:file-center:query'
      AND `type` = 3
  );

SET @file_center_query_id := COALESCE(
  (
    SELECT `id`
    FROM `system_menu`
    WHERE `permission` = 'system:file-center:query'
      AND `type` = 3
    ORDER BY `id`
    LIMIT 1
  ),
  @file_center_query_id
);

-- Preserve intentional page access. The initial migration grants the page only to SUPER_ADMIN;
-- any later explicit page assignment also receives the query capability required to open it.
INSERT INTO `system_role_menu` (`id`, `role_id`, `menu_id`)
SELECT seed.`next_id` + ROW_NUMBER() OVER (ORDER BY missing.`role_id`) - 1,
       missing.`role_id`,
       @file_center_query_id
FROM (
  SELECT DISTINCT page_access.`role_id`
  FROM `system_role_menu` page_access
  LEFT JOIN `system_role_menu` existing
    ON existing.`role_id` = page_access.`role_id`
   AND existing.`menu_id` = @file_center_query_id
  WHERE page_access.`menu_id` = @file_center_menu_id
    AND existing.`id` IS NULL
) missing
CROSS JOIN (
  SELECT COALESCE(MAX(`id`), 0) + 1 AS `next_id`
  FROM `system_role_menu`
) seed
WHERE @file_center_menu_id IS NOT NULL
  AND @file_center_query_id IS NOT NULL;
