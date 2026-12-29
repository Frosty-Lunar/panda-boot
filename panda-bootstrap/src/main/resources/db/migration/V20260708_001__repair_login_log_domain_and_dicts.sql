ALTER TABLE `system_login_log`
  ADD COLUMN `login_domain` varchar(20) NOT NULL DEFAULT 'admin' COMMENT '登录端：admin / user' AFTER `user_id`;

UPDATE `system_login_log`
SET `login_domain` = 'admin'
WHERE `login_domain` IS NULL
   OR TRIM(`login_domain`) = ''
   OR `login_domain` NOT IN ('admin', 'user');

ALTER TABLE `system_login_log`
  MODIFY `login_domain` varchar(20) NOT NULL DEFAULT 'admin' COMMENT '登录端：admin / user';

ALTER TABLE `system_login_log`
  ADD CONSTRAINT `chk_system_login_log_domain` CHECK (`login_domain` IN ('admin', 'user'));

CREATE INDEX `idx_system_login_log_domain_user_status`
  ON `system_login_log` (`login_domain`, `user_id`, `login_status`, `logout_time`);

CREATE INDEX `idx_system_login_log_domain_time`
  ON `system_login_log` (`login_domain`, `login_time`);

SET @login_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'login_type' LIMIT 1);
SET @next_dict_type_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_type`);

INSERT INTO `system_dict_type` (`id`, `name_zh_cn`, `name_en`, `type_code`, `status`, `remark`)
SELECT @next_dict_type_id, '登录类型', 'Login Type', 'login_type', 0, '系统登录方式字典'
WHERE @login_type_id IS NULL;

SET @login_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'login_type' LIMIT 1);

UPDATE `system_dict_item`
SET `type_code` = 'login_type', `sort` = 1, `label_zh_cn` = '用户名密码登录', `label_en` = 'Password Login', `tag_type` = 'primary', `status` = 0
WHERE `dict_type_id` = @login_type_id AND `value` = '1';
SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `type_code`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @login_type_id, 'login_type', 1, '用户名密码登录', 'Password Login', '1', 'primary', '#1677ff', '账号密码登录', 0
WHERE NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @login_type_id AND `value` = '1');

UPDATE `system_dict_item`
SET `type_code` = 'login_type', `sort` = 2, `label_zh_cn` = '手机号登录', `label_en` = 'Phone Login', `tag_type` = 'processing', `status` = 0
WHERE `dict_type_id` = @login_type_id AND `value` = '2';
SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `type_code`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @login_type_id, 'login_type', 2, '手机号登录', 'Phone Login', '2', 'processing', '#1677ff', '手机号登录', 0
WHERE NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @login_type_id AND `value` = '2');

UPDATE `system_dict_item`
SET `type_code` = 'login_type', `sort` = 3, `label_zh_cn` = '邮箱登录', `label_en` = 'Email Login', `tag_type` = 'processing', `status` = 0
WHERE `dict_type_id` = @login_type_id AND `value` = '3';
SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `type_code`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @login_type_id, 'login_type', 3, '邮箱登录', 'Email Login', '3', 'processing', '#1677ff', '邮箱登录', 0
WHERE NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @login_type_id AND `value` = '3');

UPDATE `system_dict_item`
SET `type_code` = 'login_type', `sort` = 4, `label_zh_cn` = '第三方登录', `label_en` = 'Third-party Login', `tag_type` = 'default', `status` = 0
WHERE `dict_type_id` = @login_type_id AND `value` = '4';
SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `type_code`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @login_type_id, 'login_type', 4, '第三方登录', 'Third-party Login', '4', 'default', NULL, '第三方登录', 0
WHERE NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @login_type_id AND `value` = '4');

UPDATE `system_dict_item`
SET `type_code` = 'login_type', `sort` = 5, `label_zh_cn` = '权限异常访问', `label_en` = 'Permission Denied', `tag_type` = 'error', `status` = 0
WHERE `dict_type_id` = @login_type_id AND `value` = '5';
SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `type_code`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @login_type_id, 'login_type', 5, '权限异常访问', 'Permission Denied', '5', 'error', '#ff4d4f', '权限不足访问被拒绝', 0
WHERE NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @login_type_id AND `value` = '5');

SET @login_status_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'login_status' LIMIT 1);
SET @next_dict_type_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_type`);

INSERT INTO `system_dict_type` (`id`, `name_zh_cn`, `name_en`, `type_code`, `status`, `remark`)
SELECT @next_dict_type_id, '登录状态', 'Login Status', 'login_status', 0, '系统登录状态字典'
WHERE @login_status_id IS NULL;

SET @login_status_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'login_status' LIMIT 1);

UPDATE `system_dict_item`
SET `type_code` = 'login_status', `sort` = 1, `label_zh_cn` = '成功', `label_en` = 'Success', `tag_type` = 'success', `status` = 0
WHERE `dict_type_id` = @login_status_id AND `value` = '1';
SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `type_code`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @login_status_id, 'login_status', 1, '成功', 'Success', '1', 'success', '#52c41a', '登录成功', 0
WHERE NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @login_status_id AND `value` = '1');

UPDATE `system_dict_item`
SET `type_code` = 'login_status', `sort` = 2, `label_zh_cn` = '失败', `label_en` = 'Failure', `tag_type` = 'error', `status` = 0
WHERE `dict_type_id` = @login_status_id AND `value` = '0';
SET @next_dict_item_id := (SELECT COALESCE(MAX(`id`), 0) + 1 FROM `system_dict_item`);
INSERT INTO `system_dict_item` (`id`, `dict_type_id`, `type_code`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `color_type`, `remark`, `status`)
SELECT @next_dict_item_id, @login_status_id, 'login_status', 2, '失败', 'Failure', '0', 'error', '#ff4d4f', '登录失败', 0
WHERE NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @login_status_id AND `value` = '0');

DELETE di
FROM `system_dict_item` di
JOIN `system_dict_type` dt ON dt.`id` = di.`dict_type_id`
WHERE dt.`type_code` IN ('sys_login_type', 'sys_login_status');

DELETE FROM `system_dict_type`
WHERE `type_code` IN ('sys_login_type', 'sys_login_status');
