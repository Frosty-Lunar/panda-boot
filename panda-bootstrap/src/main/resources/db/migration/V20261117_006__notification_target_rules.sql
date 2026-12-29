-- 发布范围规则段（对齐 Panis「添加规则」：一段段规则，包含/排除可叠加）
-- 规则 JSON: [{mode:INCLUDE|EXCLUDE, targetType:ALL|ROLE|USER, ids:[...]}]
ALTER TABLE `system_notification`
  ADD COLUMN `target_rules` text DEFAULT NULL COMMENT '发布范围规则 JSON：[{mode,targetType,ids}]' AFTER `priority`,
  ADD COLUMN `target_include_all` tinyint NOT NULL DEFAULT 0 COMMENT '包含段中是否存在全体成员规则：1=是' AFTER `target_rules`,
  ADD COLUMN `target_exclude_all` tinyint NOT NULL DEFAULT 0 COMMENT '排除段中是否存在全体成员规则：1=是' AFTER `target_include_all`;

-- 受众明细表按「规则类型 + 规则方式」区分，支撑多段规则混合存储
ALTER TABLE `system_notification_target`
  ADD COLUMN `target_type` varchar(10) NOT NULL DEFAULT '' COMMENT '规则目标类型：ROLE/USER；旧数据为空串，由主表 target_type 解释' AFTER `target_id`,
  ADD COLUMN `mode` varchar(12) NOT NULL DEFAULT 'INCLUDE' COMMENT '规则方式：INCLUDE=包含，EXCLUDE=排除' AFTER `target_type`,
  DROP PRIMARY KEY,
  ADD PRIMARY KEY (`notification_id`, `target_type`, `target_id`, `mode`);

-- 发布范围字典补充「规则」项（存量 ALL/ROLE/USER 标签见 V20261117_004）
SET @notification_target_type_id := (SELECT `id` FROM `system_dict_type` WHERE `type_code` = 'notification_target_type' LIMIT 1);

INSERT INTO `system_dict_item` (`dict_type_id`, `sort`, `label_zh_cn`, `label_en`, `value`, `tag_type`, `status`, `color_type`, `remark`, `creator`, `create_time`, `updater`, `update_time`)
SELECT @notification_target_type_id, 4, '规则', 'Rules', 'RULES', 'info', 0, '#8c8c8c', '按规则段组合的发布范围（包含/排除叠加）', 0, NOW(), 0, NOW()
WHERE @notification_target_type_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM `system_dict_item` WHERE `dict_type_id` = @notification_target_type_id AND `value` = 'RULES');
