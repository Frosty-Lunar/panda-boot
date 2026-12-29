-- File Center is a separately authorized whole-bucket, read-only administrative capability.
SET @system_menu_id := (
  SELECT id FROM system_menu
  WHERE path IN ('/system', 'system') AND type IN (1, 2)
  ORDER BY id LIMIT 1
);

SET @file_center_menu_id := 2026080900101;

INSERT INTO system_menu (
  id, name, title_zh_cn, title_en, permission, type, sort, parent_id,
  path, icon, component, component_name, status, visible, keep_alive,
  redirect, active_path, link, iframe_src, affix, badge, badge_type,
  hide_breadcrumb, always_show, creator, create_time, updater, update_time
)
SELECT
  @file_center_menu_id, 'SystemFileCenter', '文件中心', 'File Center',
  'system:file-center:query', 2, 85, @system_menu_id,
  'file-center', 'lucide:folder-cloud', 'system/file-center/index', 'SystemFileCenter',
  0, 1, 1, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE @system_menu_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM system_menu
    WHERE (parent_id = @system_menu_id AND path = 'file-center')
       OR permission = 'system:file-center:query'
  );

SET @file_center_menu_id := COALESCE(
  (SELECT id FROM system_menu
   WHERE (parent_id = @system_menu_id AND path = 'file-center')
      OR permission = 'system:file-center:query'
   ORDER BY id LIMIT 1),
  @file_center_menu_id
);

SET @file_center_preview_id := 2026080900102;
INSERT INTO system_menu (
  id, name, title_zh_cn, title_en, permission, type, sort, parent_id,
  path, icon, component, component_name, status, visible, keep_alive,
  redirect, active_path, link, iframe_src, affix, badge, badge_type,
  hide_breadcrumb, always_show, creator, create_time, updater, update_time
)
SELECT @file_center_preview_id, 'SystemFileCenterPreview', '文件预览', 'File Preview',
       'system:file-center:preview', 3, 10, @file_center_menu_id,
       '', NULL, NULL, NULL, 0, 0, 0, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE @system_menu_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission = 'system:file-center:preview');

SET @file_center_preview_id := COALESCE(
  (SELECT id FROM system_menu WHERE permission = 'system:file-center:preview' ORDER BY id LIMIT 1),
  @file_center_preview_id
);

SET @file_center_download_id := 2026080900103;
INSERT INTO system_menu (
  id, name, title_zh_cn, title_en, permission, type, sort, parent_id,
  path, icon, component, component_name, status, visible, keep_alive,
  redirect, active_path, link, iframe_src, affix, badge, badge_type,
  hide_breadcrumb, always_show, creator, create_time, updater, update_time
)
SELECT @file_center_download_id, 'SystemFileCenterDownload', '文件下载', 'File Download',
       'system:file-center:download', 3, 20, @file_center_menu_id,
       '', NULL, NULL, NULL, 0, 0, 0, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE @system_menu_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission = 'system:file-center:download');

SET @file_center_download_id := COALESCE(
  (SELECT id FROM system_menu WHERE permission = 'system:file-center:download' ORDER BY id LIMIT 1),
  @file_center_download_id
);

-- Do not silently grant whole-bucket access to existing regular roles. Seed only SUPER_ADMIN.
INSERT INTO system_role_menu (id, role_id, menu_id)
SELECT seed.next_id + ROW_NUMBER() OVER (ORDER BY missing.menu_id) - 1,
       missing.role_id, missing.menu_id
FROM (
  SELECT r.id AS role_id, menus.menu_id
  FROM system_role r
  JOIN (
    SELECT @file_center_menu_id AS menu_id
    UNION ALL SELECT @file_center_preview_id
    UNION ALL SELECT @file_center_download_id
  ) menus ON menus.menu_id IS NOT NULL
  LEFT JOIN system_role_menu existing
    ON existing.role_id = r.id AND existing.menu_id = menus.menu_id
  WHERE r.code = 'SUPER_ADMIN' AND existing.id IS NULL
) missing
CROSS JOIN (SELECT COALESCE(MAX(id), 0) + 1 AS next_id FROM system_role_menu) seed;
