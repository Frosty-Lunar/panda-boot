-- 公告表单对齐 Panis UI：新增「栏目」「摘要」字段（不含发布部门）
ALTER TABLE `system_notification`
  ADD COLUMN `category` varchar(32) DEFAULT NULL COMMENT '公告栏目：notification_category 字典值' AFTER `title`,
  ADD COLUMN `summary` varchar(500) DEFAULT NULL COMMENT '公告摘要；留空时由正文自动截取开头一段' AFTER `category`;

-- 栏目字典类型
INSERT INTO `system_dict_type` (`name_zh_cn`, `name_en`, `type_code`, `status`, `remark`, `creator`, `create_time`, `updater`, `update_time`)
SELECT '公告栏目', 'Announcement Category', 'notification_category', 0, '公告栏目分类：系统公告/运营资讯/安全提醒/产品动态，可在字典管理中增删', 0, NOW(), 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM `system_dict_type` WHERE `type_code` = 'notification_category');

SET @notification_category_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'notification_category' LIMIT 1);

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `status`, `color_type`, `remark`, `creator`, `create_time`, `updater`, `update_time`)
SELECT @notification_category_type_id, 1, '系统公告', 'System', 'system', 'primary', 0, '#1677ff', '平台系统级公告与维护通知', 0, NOW(), 0, NOW()
WHERE @notification_category_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_category_type_id AND `value` = 'system');

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `status`, `color_type`, `remark`, `creator`, `create_time`, `updater`, `update_time`)
SELECT @notification_category_type_id, 2, '运营资讯', 'Operations', 'operation', 'success', 0, '#52c41a', '运营活动与业务资讯', 0, NOW(), 0, NOW()
WHERE @notification_category_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_category_type_id AND `value` = 'operation');

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `status`, `color_type`, `remark`, `creator`, `create_time`, `updater`, `update_time`)
SELECT @notification_category_type_id, 3, '安全提醒', 'Security', 'security', 'warning', 0, '#faad14', '安全规范与风险提醒', 0, NOW(), 0, NOW()
WHERE @notification_category_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_category_type_id AND `value` = 'security');

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `status`, `color_type`, `remark`, `creator`, `create_time`, `updater`, `update_time`)
SELECT @notification_category_type_id, 4, '产品动态', 'Product', 'product', 'processing', 0, '#1677ff', '产品更新与功能上线说明', 0, NOW(), 0, NOW()
WHERE @notification_category_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_category_type_id AND `value` = 'product');
