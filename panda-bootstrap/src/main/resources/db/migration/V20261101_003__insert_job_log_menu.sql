-- 全局任务执行日志页面：复用 system:job:querySystemJobLog 权限，挂在系统管理目录下、定时任务菜单之后
SET @system_menu_id := (
  SELECT id FROM system_menu
  WHERE path IN ('/system', 'system') AND type IN (1, 2)
  ORDER BY id LIMIT 1
);

SET @job_sort := (
  SELECT sort FROM system_menu
  WHERE component = 'system/job/index'
  ORDER BY id LIMIT 1
);

SET @job_log_sort := COALESCE(@job_sort + 1, 30);

INSERT INTO system_menu (
  id, name, title_zh_cn, title_en, permission, type, sort, parent_id,
  path, icon, component, component_name, status, visible, keep_alive,
  redirect, active_path, link, iframe_src, affix, badge, badge_type,
  hide_breadcrumb, always_show, creator, create_time, updater, update_time
)
SELECT
  2026110100301, 'SystemJobLog', '任务执行日志', 'Job Execution Logs',
  'system:job:querySystemJobLog', 2, @job_log_sort, @system_menu_id,
  'job-log', 'lucide:scroll-text', 'system/job-log/index', 'SystemJobLog',
  0, 1, 1, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE @system_menu_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM system_menu
    WHERE component = 'system/job-log/index'
       OR (parent_id = @system_menu_id AND path = 'job-log')
  );
