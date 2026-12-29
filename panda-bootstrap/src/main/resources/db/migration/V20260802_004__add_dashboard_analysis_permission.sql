-- The analysis dashboard aggregates users, access logs, login logs and notifications.
-- Model it as a button permission instead of relying only on admin login.
SET @dashboard_root_id := (
  SELECT `id`
  FROM `system_menu`
  WHERE `path` = '/analytics'
    AND `type` = 1
  ORDER BY `id`
  LIMIT 1
);

SET @analysis_menu_id := (
  SELECT `id`
  FROM `system_menu`
  WHERE `parent_id` = @dashboard_root_id
    AND `path` = 'analytics'
    AND `type` = 2
  ORDER BY `id`
  LIMIT 1
);

SET @analysis_permission_menu_id := 2026080200401;

INSERT INTO `system_menu` (
  `id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`,
  `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`,
  `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`,
  `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`
)
SELECT
  @analysis_permission_menu_id,
  'DashboardAnalysisQuery',
  '仪表盘分析查询',
  'Dashboard Analysis Query',
  'dashboard:analysis:query',
  3,
  1,
  @analysis_menu_id,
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
WHERE @analysis_menu_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1
    FROM `system_menu`
    WHERE `permission` = 'dashboard:analysis:query'
  );

SET @analysis_permission_menu_id := COALESCE(
  (
    SELECT `id`
    FROM `system_menu`
    WHERE `permission` = 'dashboard:analysis:query'
    ORDER BY `id`
    LIMIT 1
  ),
  @analysis_permission_menu_id
);

-- Existing roles that can access the dashboard menu retain access to its analysis endpoint.
INSERT INTO `system_role_menu` (`id`, `role_id`, `menu_id`)
SELECT seed.`next_id` + ROW_NUMBER() OVER (ORDER BY missing.`role_id`) - 1,
       missing.`role_id`,
       @analysis_permission_menu_id
FROM (
  SELECT DISTINCT rm.`role_id`
  FROM `system_role_menu` rm
  JOIN `system_menu` m ON m.`id` = rm.`menu_id`
  JOIN `system_role` r ON r.`id` = rm.`role_id`
  LEFT JOIN `system_role_menu` existing
    ON existing.`role_id` = rm.`role_id`
   AND existing.`menu_id` = @analysis_permission_menu_id
  WHERE r.`platform_scope` IN ('admin', 'both')
    AND m.`id` IN (@dashboard_root_id, @analysis_menu_id)
    AND existing.`id` IS NULL
) missing
CROSS JOIN (
  SELECT COALESCE(MAX(`id`), 0) + 1 AS `next_id`
  FROM `system_role_menu`
) seed
WHERE @analysis_permission_menu_id IS NOT NULL;
