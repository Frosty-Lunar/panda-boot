CREATE TABLE `system_user_saved_view` (
  `id` VARCHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `user_id` BIGINT NOT NULL,
  `page_key` VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `name` VARCHAR(80) NOT NULL,
  `is_default` BOOLEAN NOT NULL DEFAULT FALSE,
  `default_slot` TINYINT GENERATED ALWAYS AS (IF(`is_default`, 1, NULL)) STORED,
  `version` INT NOT NULL DEFAULT 1,
  `snapshot` JSON NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_saved_view_name` (`user_id`, `page_key`, `name`),
  UNIQUE KEY `uk_user_saved_view_default` (`user_id`, `page_key`, `default_slot`),
  CONSTRAINT `fk_user_saved_view_user` FOREIGN KEY (`user_id`)
    REFERENCES `system_users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户页面筛选视图';
