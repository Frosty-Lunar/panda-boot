-- 当前账号绑定的页面视图模板：一个用户、一个页面一条当前模板。
-- 查询区、列配置和列顺序统一存入 JSON，与主题/布局等界面偏好隔离。
CREATE TABLE IF NOT EXISTS `system_user_view_template` (
  `user_id` BIGINT NOT NULL COMMENT '用户 ID',
  `page_key` VARCHAR(64) NOT NULL COMMENT '页面标识',
  `view_config` JSON NOT NULL COMMENT '页面视图配置',
  `schema_version` INT NOT NULL DEFAULT 1 COMMENT '配置结构版本',
  `updated_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  PRIMARY KEY (`user_id`, `page_key`),
  CONSTRAINT `fk_user_view_template_user` FOREIGN KEY (`user_id`)
    REFERENCES `system_users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户绑定的页面视图模板';
