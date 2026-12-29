-- 任务执行日志菜单归位到系统监控目录下(与其他日志类菜单相邻)
SET @monitor_menu_id := (
  SELECT id FROM system_menu
  WHERE path IN ('/monitor', 'monitor') AND type = 1
  ORDER BY id LIMIT 1
);

UPDATE system_menu
SET parent_id = @monitor_menu_id,
    sort = 5,
    component = 'monitor/job-log/index'
WHERE id = 2026110100301
  AND component = 'system/job-log/index'
  AND @monitor_menu_id IS NOT NULL;
