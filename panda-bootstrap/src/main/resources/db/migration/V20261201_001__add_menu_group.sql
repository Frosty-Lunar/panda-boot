-- 菜单分组：侧边栏按「常用 / 运维」分组展示，分组由字典 system_menu_group 驱动。
-- group_code 存字典键值（common / ops），为空表示不分组。
-- 列可能已由手工脚本加过，这里做成幂等的，避免 Flyway 重复执行时失败。
SET @column_exists := (
  SELECT COUNT(*)
  FROM `information_schema`.`COLUMNS`
  WHERE `TABLE_SCHEMA` = DATABASE()
    AND `TABLE_NAME` = 'system_menu'
    AND `COLUMN_NAME` = 'group_code'
);
SET @ddl := IF(
  @column_exists = 0,
  'ALTER TABLE `system_menu` ADD COLUMN `group_code` varchar(50) NOT NULL DEFAULT '''' COMMENT ''菜单分组，字典类型：system_menu_group'' AFTER `type`',
  'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

INSERT INTO `system_dict_type` (`id`, `name_zh_cn`, `name_en`, `type_code`, `status`, `remark`)
SELECT 2026120100001, '菜单分组', 'Menu Group', 'system_menu_group', 0, '侧边栏菜单的分组归属'
WHERE NOT EXISTS (SELECT 1 FROM `system_dict_type` WHERE `type_code` = 'system_menu_group');

INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `status`, `remark`)
SELECT 2026120100101, t.`id`, 1, '常用', 'Common', 'common', 0, '日常高频使用的菜单'
FROM `system_dict_type` t
WHERE t.`type_code` = 'system_menu_group'
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` i WHERE i.`dict_type_id` = t.`id` AND i.`value` = 'common');

INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `status`, `remark`)
SELECT 2026120100102, t.`id`, 2, '运维', 'Operations', 'ops', 0, '监控、日志等运维类菜单'
FROM `system_dict_type` t
WHERE t.`type_code` = 'system_menu_group'
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` i WHERE i.`dict_type_id` = t.`id` AND i.`value` = 'ops');

-- 初始归属：仪表盘与系统管理归常用，系统监控归运维
UPDATE `system_menu` SET `group_code` = 'common'
WHERE `type` = 1 AND `path` IN ('/analytics', '/system');

UPDATE `system_menu` SET `group_code` = 'ops'
WHERE `type` = 1 AND `path` = '/monitor';
