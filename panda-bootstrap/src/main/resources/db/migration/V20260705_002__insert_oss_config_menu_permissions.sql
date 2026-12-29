SET @oss_menu_parent_id := COALESCE((SELECT `id` FROM `system_menu` WHERE `path` IN ('/system', 'system') AND `type` IN (1, 2) ORDER BY `id` LIMIT 1), 0);
SET @oss_menu_id := 2026070500201;

INSERT INTO `system_menu` (`id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`, `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`, `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`, `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`)
SELECT @oss_menu_id, 'SystemOssConfig', 'OSS配置', 'OSS Config', '', 2, 80, @oss_menu_parent_id, 'oss-config', 'lucide:hard-drive-upload', 'system/oss-config/index', 'SystemOssConfig', 0, 1, 1, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `system_menu` WHERE `path` = 'oss-config' AND `parent_id` = @oss_menu_parent_id);

SET @oss_menu_id := COALESCE((SELECT `id` FROM `system_menu` WHERE `path` = 'oss-config' AND `parent_id` = @oss_menu_parent_id ORDER BY `id` LIMIT 1), @oss_menu_id);

INSERT INTO `system_menu` (`id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`, `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`, `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`, `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`)
SELECT 2026070500211, 'SystemOssConfigQuery', 'OSS配置查询', 'OSS Config Query', 'system:oss-config:query', 3, 10, @oss_menu_id, '', NULL, NULL, NULL, 0, 0, 0, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `system_menu` WHERE `permission` = 'system:oss-config:query');

INSERT INTO `system_menu` (`id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`, `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`, `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`, `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`)
SELECT 2026070500212, 'SystemOssConfigFind', 'OSS配置详情', 'OSS Config Detail', 'system:oss-config:find', 3, 20, @oss_menu_id, '', NULL, NULL, NULL, 0, 0, 0, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `system_menu` WHERE `permission` = 'system:oss-config:find');

INSERT INTO `system_menu` (`id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`, `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`, `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`, `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`)
SELECT 2026070500213, 'SystemOssConfigAdd', 'OSS配置新增', 'OSS Config Add', 'system:oss-config:add', 3, 30, @oss_menu_id, '', NULL, NULL, NULL, 0, 0, 0, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `system_menu` WHERE `permission` = 'system:oss-config:add');

INSERT INTO `system_menu` (`id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`, `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`, `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`, `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`)
SELECT 2026070500214, 'SystemOssConfigUpdate', 'OSS配置修改', 'OSS Config Update', 'system:oss-config:update', 3, 40, @oss_menu_id, '', NULL, NULL, NULL, 0, 0, 0, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `system_menu` WHERE `permission` = 'system:oss-config:update');

INSERT INTO `system_menu` (`id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`, `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`, `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`, `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`)
SELECT 2026070500215, 'SystemOssConfigDelete', 'OSS配置删除', 'OSS Config Delete', 'system:oss-config:delete', 3, 50, @oss_menu_id, '', NULL, NULL, NULL, 0, 0, 0, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `system_menu` WHERE `permission` = 'system:oss-config:delete');

INSERT INTO `system_menu` (`id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`, `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`, `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`, `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`)
SELECT 2026070500216, 'SystemOssConfigUpdateStatus', 'OSS配置启停', 'OSS Config Status', 'system:oss-config:update-status', 3, 60, @oss_menu_id, '', NULL, NULL, NULL, 0, 0, 0, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `system_menu` WHERE `permission` = 'system:oss-config:update-status');

INSERT INTO `system_menu` (`id`, `name`, `title_zh_cn`, `title_en`, `permission`, `type`, `sort`, `parent_id`, `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`, `redirect`, `active_path`, `link`, `iframe_src`, `affix`, `badge`, `badge_type`, `hide_breadcrumb`, `always_show`, `creator`, `create_time`, `updater`, `update_time`)
SELECT 2026070500217, 'SystemOssConfigCheck', 'OSS配置检测', 'OSS Config Check', 'system:oss-config:check', 3, 70, @oss_menu_id, '', NULL, NULL, NULL, 0, 0, 0, NULL, NULL, NULL, NULL, 0, NULL, NULL, 0, 0, 0, NOW(), 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `system_menu` WHERE `permission` = 'system:oss-config:check');
