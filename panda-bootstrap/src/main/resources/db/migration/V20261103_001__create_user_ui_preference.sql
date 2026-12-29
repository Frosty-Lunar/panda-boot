-- Account-scoped UI choices; an absent/empty override inherits application defaults.
CREATE TABLE `system_user_ui_preference` (
  `user_id` BIGINT NOT NULL,
  `app_key` VARCHAR(32) NOT NULL,
  `skin_id` VARCHAR(64) NULL,
  `layout_config` JSON NOT NULL,
  `general_config` JSON NOT NULL,
  `schema_version` INT NOT NULL DEFAULT 1,
  `version` INT NOT NULL DEFAULT 1,
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`user_id`, `app_key`),
  CONSTRAINT `fk_ui_preference_user` FOREIGN KEY (`user_id`)
    REFERENCES `system_users` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_ui_preference_version` CHECK (`version` > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户界面偏好（皮肤、布局、通用设置独立）';
