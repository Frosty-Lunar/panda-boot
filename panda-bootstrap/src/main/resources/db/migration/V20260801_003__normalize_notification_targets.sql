CREATE TABLE `system_notification_target` (
  `notification_id` BIGINT NOT NULL COMMENT '通知ID',
  `target_id` BIGINT NOT NULL COMMENT '目标用户或角色ID',
  PRIMARY KEY (`notification_id`, `target_id`),
  KEY `idx_system_notification_target_target` (`target_id`, `notification_id`),
  CONSTRAINT `fk_system_notification_target_notification`
    FOREIGN KEY (`notification_id`) REFERENCES `system_notification` (`id`)
    ON UPDATE RESTRICT ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通知受众关系表';

INSERT INTO `system_notification_target` (`notification_id`, `target_id`)
SELECT n.`id`, targets.`target_id`
FROM `system_notification` n
JOIN JSON_TABLE(
  n.`target_ids`,
  '$[*]' COLUMNS (`target_id` BIGINT PATH '$')
) targets
WHERE n.`target_type` IN ('ROLE', 'USER')
  AND n.`target_ids` IS NOT NULL;

ALTER TABLE `system_notification`
  DROP INDEX `idx_system_notification_status_login_created`,
  DROP COLUMN `target_ids`,
  ADD KEY `idx_system_notification_status_login_created`
    (`status`, `target_login_type`, `create_time` DESC, `id` DESC);
