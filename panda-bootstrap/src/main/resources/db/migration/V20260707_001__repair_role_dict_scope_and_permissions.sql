-- Normalize role platform scope semantics and remove duplicated frontend-only role dictionaries.
-- This migration is intentionally data-first: clean historical rows before tightening the column contract.

UPDATE `system_role`
SET `platform_scope` = 'both'
WHERE `platform_scope` IS NULL
   OR TRIM(`platform_scope`) = ''
   OR `platform_scope` NOT IN ('admin', 'user', 'both');

UPDATE `system_role`
SET `platform_scope` = 'admin'
WHERE `code` = 'SUPER_ADMIN';

UPDATE `system_role`
SET `platform_scope` = 'user'
WHERE `code` = 'USER';

ALTER TABLE `system_role`
  MODIFY `platform_scope` varchar(20) NOT NULL DEFAULT 'both' COMMENT '角色终端范围：admin / user / both';

SET @scope_check_exists := (
  SELECT COUNT(*)
  FROM `information_schema`.`TABLE_CONSTRAINTS`
  WHERE `CONSTRAINT_SCHEMA` = DATABASE()
    AND `TABLE_NAME` = 'system_role'
    AND `CONSTRAINT_NAME` = 'chk_system_role_platform_scope'
    AND `CONSTRAINT_TYPE` = 'CHECK'
);
SET @scope_check_sql := IF(
  @scope_check_exists = 0,
  'ALTER TABLE `system_role` ADD CONSTRAINT `chk_system_role_platform_scope` CHECK (`platform_scope` IN (''admin'', ''user'', ''both''))',
  'SELECT 1'
);
PREPARE scope_check_stmt FROM @scope_check_sql;
EXECUTE scope_check_stmt;
DEALLOCATE PREPARE scope_check_stmt;

SET @role_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'role_type' LIMIT 1);
SET @next_dict_type_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_type`);

INSERT INTO `system_dict_type` (`id`, `name_zh_cn`, `name_en`, `type_code`, `status`, `remark`)
SELECT @next_dict_type_id, '角色类型', 'Role Type', 'role_type', 0, '系统统一角色类型字典'
WHERE @role_type_id IS NULL;

SET @role_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'role_type' LIMIT 1);

UPDATE `system_dict_item`
SET `sort` = 1,
    `label_zh_cn` = '内置角色',
    `label_en` = 'System Role',
    `tag_type` = 'primary',
    `status` = 0
WHERE `dict_type_id` = @role_type_id
  AND `value` = '1';

SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @role_type_id, 1, '内置角色', 'System Role', '1', 'primary', '#1677ff', '系统内置角色类型', 0
WHERE NOT EXISTS (
  SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @role_type_id AND `value` = '1'
);

UPDATE `system_dict_item`
SET `sort` = 2,
    `label_zh_cn` = '自定义角色',
    `label_en` = 'Custom Role',
    `tag_type` = 'default',
    `status` = 0
WHERE `dict_type_id` = @role_type_id
  AND `value` = '2';

SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @role_type_id, 2, '自定义角色', 'Custom Role', '2', 'default', NULL, '业务自定义角色类型', 0
WHERE NOT EXISTS (
  SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @role_type_id AND `value` = '2'
);

SET @role_platform_scope_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'role_platform_scope' LIMIT 1);
SET @next_dict_type_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_type`);

INSERT INTO `system_dict_type` (`id`, `name_zh_cn`, `name_en`, `type_code`, `status`, `remark`)
SELECT @next_dict_type_id, '角色终端范围', 'Role Platform Scope', 'role_platform_scope', 0, '系统统一角色终端范围字典'
WHERE @role_platform_scope_id IS NULL;

SET @role_platform_scope_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'role_platform_scope' LIMIT 1);

UPDATE `system_dict_item`
SET `sort` = 1,
    `label_zh_cn` = '管理端',
    `label_en` = 'Admin',
    `tag_type` = 'processing',
    `status` = 0
WHERE `dict_type_id` = @role_platform_scope_id
  AND `value` = 'admin';

SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @role_platform_scope_id, 1, '管理端', 'Admin', 'admin', 'processing', '#1677ff', '仅管理端可用', 0
WHERE NOT EXISTS (
  SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @role_platform_scope_id AND `value` = 'admin'
);

UPDATE `system_dict_item`
SET `sort` = 2,
    `label_zh_cn` = '用户端',
    `label_en` = 'User',
    `tag_type` = 'success',
    `status` = 0
WHERE `dict_type_id` = @role_platform_scope_id
  AND `value` = 'user';

SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @role_platform_scope_id, 2, '用户端', 'User', 'user', 'success', '#52c41a', '仅用户端可用', 0
WHERE NOT EXISTS (
  SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @role_platform_scope_id AND `value` = 'user'
);

UPDATE `system_dict_item`
SET `sort` = 3,
    `label_zh_cn` = '通用',
    `label_en` = 'Both',
    `tag_type` = 'default',
    `status` = 0
WHERE `dict_type_id` = @role_platform_scope_id
  AND `value` = 'both';

SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @role_platform_scope_id, 3, '通用', 'Both', 'both', 'default', NULL, '管理端和用户端通用', 0
WHERE NOT EXISTS (
  SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @role_platform_scope_id AND `value` = 'both'
);

DELETE di
FROM `system_dict_item` di
JOIN `system_dict_type` dt ON dt.`id` = di.`dict_type_id`
WHERE dt.`type_code` IN ('system_role_type', 'system_role_platform_scope');

DELETE FROM `system_dict_type`
WHERE `type_code` IN ('system_role_type', 'system_role_platform_scope');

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
    AND rm.`id` IS NULL
) missing
CROSS JOIN (
  SELECT COALESCE(MAX(`id`), 0) + 1 AS `next_id` FROM `system_role_menu`
) seed;
