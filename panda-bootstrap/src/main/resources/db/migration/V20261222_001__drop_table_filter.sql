-- 移除表格筛选（高级筛选/筛选视图/字段配置）相关的表与权限。
-- 历史迁移脚本 V20261202_001/002 保留不动（Flyway checksum），此处做清理。
--
-- 先删角色-菜单关联，再删菜单，最后删表，避免残留外键关联数据。

DELETE FROM system_role_menu
WHERE menu_id IN (
  SELECT id FROM system_menu
  WHERE permission IN ('system:table-filter:query', 'system:table-filter:update')
);

DELETE FROM system_menu
WHERE permission IN ('system:table-filter:query', 'system:table-filter:update');

DROP TABLE IF EXISTS system_table_filter_view;
DROP TABLE IF EXISTS system_table_filter_field;
