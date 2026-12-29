-- Add Druid monitor menu under monitor module.
SET @monitor_menu_parent_id := COALESCE(
  (
    SELECT `id`
    FROM `system_menu`
    WHERE `path` IN ('/monitor', 'monitor')
      AND `type` IN (1, 2)
    ORDER BY `id`
    LIMIT 1
  ),
  0
);

SET @druid_menu_id := 2026071200101;

INSERT INTO `system_menu` (
  `id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`,
  `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`,
  `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`,
  `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`
)
SELECT
  @druid_menu_id,
  'MonitorDruid',
  'Druid监控',
  'Druid Monitor',
  '',
  2,
  90,
  @monitor_menu_parent_id,
  'druid',
  'lucide:database-zap',
  'IFrameView',
  'MonitorDruid',
  0,
  1,
  1,
  NULL,
  NULL,
  NULL,
  '/druid/',
  0,
  NULL,
  NULL,
  0,
  0,
  0,
  NOW(),
  0,
  NOW()
WHERE NOT EXISTS (
  SELECT 1
  FROM `system_menu`
  WHERE `path` = 'druid'
    AND `parent_id` = @monitor_menu_parent_id
);

SET @druid_menu_id := COALESCE(
  (
    SELECT `id`
    FROM `system_menu`
    WHERE `path` = 'druid'
      AND `parent_id` = @monitor_menu_parent_id
    ORDER BY `id`
    LIMIT 1
  ),
  @druid_menu_id
);

INSERT INTO `system_menu` (
  `id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`,
  `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`,
  `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`,
  `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`
)
SELECT
  2026071200111,
  'MonitorDruidQuery',
  'Druid监控查询',
  'Druid Monitor Query',
  'monitor:druid:query',
  3,
  10,
  @druid_menu_id,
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
WHERE NOT EXISTS (
  SELECT 1
  FROM `system_menu`
  WHERE `permission` = 'monitor:druid:query'
);

-- Ensure SUPER_ADMIN has the new menus.
INSERT INTO `system_role_menu` (`id`, `role_id`, `menu_id`)
SELECT seed.`next_id` + ROW_NUMBER() OVER (ORDER BY missing.`menu_id`) - 1,
       missing.`role_id`,
       missing.`menu_id`
FROM (
  SELECT r.`id` AS `role_id`, m.`id` AS `menu_id`
  FROM `system_role` r
  JOIN `system_menu` m
  LEFT JOIN `system_role_menu` rm
    ON rm.`role_id` = r.`id`
   AND rm.`menu_id` = m.`id`
  WHERE r.`code` = 'SUPER_ADMIN'
    AND m.`status` = 0
    AND m.`id` IN (@druid_menu_id, 2026071200111)
    AND rm.`id` IS NULL
) missing
CROSS JOIN (
  SELECT COALESCE(MAX(`id`), 0) + 1 AS `next_id` FROM `system_role_menu`
) seed;
