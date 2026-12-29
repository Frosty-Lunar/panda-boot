-- Repair dictionary source-of-truth drift and role/menu boundary data.
-- Keep backend DictTypeConstants, frontend dict cache keys, and persisted dict rows aligned.

UPDATE `system_dict_item` di
JOIN `system_dict_type` dt ON dt.`id` = di.`dict_type_id`
SET di.`type_code` = dt.`type_code`
WHERE di.`dict_type_id` IS NOT NULL
  AND di.`type_code` <> dt.`type_code`;

-- Merge the historical user gender code into the backend constant: system_user_sex.
SET @target_user_sex_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'system_user_sex' LIMIT 1);
SET @legacy_user_sex_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'sys_user_sex' LIMIT 1);
SET @next_dict_type_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_type`);

INSERT INTO `system_dict_type` (`id`, `name_zh_cn`, `name_en`, `type_code`, `status`, `remark`)
SELECT @next_dict_type_id, '用户性别', 'User Gender', 'system_user_sex', 0, '系统统一用户性别字典'
WHERE @target_user_sex_type_id IS NULL
  AND @legacy_user_sex_type_id IS NULL;

INSERT INTO `system_dict_type` (`id`, `name_zh_cn`, `name_en`, `type_code`, `status`, `remark`)
SELECT @next_dict_type_id, `name_zh_cn`, `name_en`, 'system_user_sex', `status`, `remark`
FROM `system_dict_type`
WHERE `id` = @legacy_user_sex_type_id
  AND @target_user_sex_type_id IS NULL;

SET @target_user_sex_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'system_user_sex' LIMIT 1);
SET @legacy_user_sex_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'sys_user_sex' LIMIT 1);

UPDATE `system_dict_item` legacy
LEFT JOIN `system_dict_item` target
  ON target.`dict_type_id` = @target_user_sex_type_id
 AND target.`value` = legacy.`value`
SET legacy.`dict_type_id` = @target_user_sex_type_id,
    legacy.`type_code` = 'system_user_sex'
WHERE @legacy_user_sex_type_id IS NOT NULL
  AND legacy.`dict_type_id` = @legacy_user_sex_type_id
  AND target.`id` IS NULL;

DELETE legacy
FROM `system_dict_item` legacy
WHERE @legacy_user_sex_type_id IS NOT NULL
  AND legacy.`dict_type_id` = @legacy_user_sex_type_id;

DELETE FROM `system_dict_type`
WHERE `type_code` = 'sys_user_sex';

UPDATE `system_dict_item` di
JOIN `system_dict_type` dt ON dt.`id` = di.`dict_type_id`
SET di.`type_code` = dt.`type_code`
WHERE di.`dict_type_id` IS NOT NULL
  AND di.`type_code` <> dt.`type_code`;

-- User-facing roles must never carry backend menu grants.
DELETE rm
FROM `system_role_menu` rm
JOIN `system_role` r ON r.`id` = rm.`role_id`
WHERE r.`platform_scope` = 'user';

-- Menu grants are meaningful only for enabled backend menus.
DELETE rm
FROM `system_role_menu` rm
JOIN `system_menu` m ON m.`id` = rm.`menu_id`
WHERE m.`status` <> 0;
