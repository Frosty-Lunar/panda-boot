-- 表格筛选的权限：查询筛选项设置、修改筛选项设置。
--
-- 这两项是「表格级设置」的权限，挂在系统管理目录下，作为按钮级权限（type = 3）。
-- 普通用户读字段配置与个人视图不校验权限，只要登录即可。
SET @system_menu_id := (
  SELECT id FROM system_menu
  WHERE path IN ('/system', 'system') AND type IN (1, 2)
  ORDER BY id LIMIT 1
);

INSERT INTO system_menu (
  id, name, title_zh_cn, title_en, permission, type, sort, parent_id,
  path, icon, component, component_name, status, visible, keep_alive,
  redirect, active_path, link, iframe_src, affix, badge, badge_type,
  hide_breadcrumb, always_show, creator, create_time, updater, update_time
)
SELECT
  2026120200001, 'QueryTableFilter', '查询筛选设置', 'Query Filter Settings',
  'system:table-filter:query', 3, 90, @system_menu_id,
  '', NULL, NULL, NULL,
  0, 1, 1, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE @system_menu_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM system_menu WHERE permission = 'system:table-filter:query'
  );

SET @system_menu_id := (
  SELECT id FROM system_menu
  WHERE path IN ('/system', 'system') AND type IN (1, 2)
  ORDER BY id LIMIT 1
);

INSERT INTO system_menu (
  id, name, title_zh_cn, title_en, permission, type, sort, parent_id,
  path, icon, component, component_name, status, visible, keep_alive,
  redirect, active_path, link, iframe_src, affix, badge, badge_type,
  hide_breadcrumb, always_show, creator, create_time, updater, update_time
)
SELECT
  2026120200002, 'UpdateTableFilter', '修改筛选设置', 'Update Filter Settings',
  'system:table-filter:update', 3, 91, @system_menu_id,
  '', NULL, NULL, NULL,
  0, 1, 1, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE @system_menu_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM system_menu WHERE permission = 'system:table-filter:update'
  );

-- 超级管理员角色默认拥有这两项权限，避免升级后管理员自己看不到筛选设置
SET @admin_role_id := (
  SELECT id FROM system_role WHERE code = 'SUPER_ADMIN' ORDER BY id LIMIT 1
);

INSERT INTO system_role_menu (role_id, menu_id, creator, create_time, updater, update_time)
SELECT
  @admin_role_id, m.id, 0, NOW(), 0, NOW()
FROM system_menu m
WHERE @admin_role_id IS NOT NULL
  AND m.permission IN ('system:table-filter:query', 'system:table-filter:update')
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu rm
    WHERE rm.role_id = @admin_role_id AND rm.menu_id = m.id
  );
