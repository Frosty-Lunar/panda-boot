-- 任务执行日志菜单更名为任务日志
UPDATE system_menu
SET title_zh_cn = '任务日志',
    title_en = 'Job Logs'
WHERE id = 2026110100301
  AND title_zh_cn = '任务执行日志';
