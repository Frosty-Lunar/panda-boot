CREATE TABLE `system_user_notification_orphan_archive` (
  `id` BIGINT NOT NULL COMMENT '原状态记录ID',
  `notification_id` BIGINT NOT NULL COMMENT '已不存在的通知ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `login_type` VARCHAR(10) NOT NULL COMMENT '登录端类型',
  `read_time` DATETIME DEFAULT NULL,
  `removed_time` DATETIME DEFAULT NULL,
  `creator` BIGINT DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `updater` BIGINT DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  `archived_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '归档时间',
  PRIMARY KEY (`id`),
  KEY `idx_notification_state_orphan_notification` (`notification_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通知状态孤儿记录归档';

INSERT INTO `system_user_notification_orphan_archive` (
  `id`, `notification_id`, `user_id`, `login_type`, `read_time`, `removed_time`,
  `creator`, `create_time`, `updater`, `update_time`
)
SELECT un.`id`, un.`notification_id`, un.`user_id`, un.`login_type`, un.`read_time`, un.`removed_time`,
       un.`creator`, un.`create_time`, un.`updater`, un.`update_time`
FROM `system_user_notification` un
LEFT JOIN `system_notification` n ON n.`id` = un.`notification_id`
WHERE n.`id` IS NULL;

DELETE un
FROM `system_user_notification` un
LEFT JOIN `system_notification` n ON n.`id` = un.`notification_id`
WHERE n.`id` IS NULL;

ALTER TABLE `system_user_notification`
  ADD CONSTRAINT `fk_system_user_notification_notification`
    FOREIGN KEY (`notification_id`) REFERENCES `system_notification` (`id`)
    ON UPDATE RESTRICT ON DELETE CASCADE;

ALTER TABLE `system_notification`
  DROP INDEX `idx_notification_status_create_time`,
  DROP INDEX `idx_system_notification_status_login_created`,
  ADD KEY `idx_system_notification_status_created` (`status`, `create_time` DESC, `id` DESC);
