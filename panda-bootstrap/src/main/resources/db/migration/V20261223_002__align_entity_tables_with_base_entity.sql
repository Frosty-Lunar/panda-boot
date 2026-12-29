-- Business entities inherit com.panda.common.entity.BaseEntity.
-- Their persistent tables use an independent snowflake-compatible id,
-- the standard audit fields, and separate unique business keys.

ALTER TABLE `system_user_ui_preference`
    ADD COLUMN `id` BIGINT NULL FIRST,
    ADD COLUMN `creator` BIGINT NULL AFTER `schema_version`,
    ADD COLUMN `create_time` DATETIME NULL AFTER `creator`,
    ADD COLUMN `updater` BIGINT NULL AFTER `create_time`,
    ADD COLUMN `update_time` DATETIME NULL AFTER `updater`;

UPDATE `system_user_ui_preference`
SET `id` = `user_id`,
    `creator` = COALESCE(`creator`, `user_id`),
    `updater` = COALESCE(`updater`, `user_id`),
    `create_time` = COALESCE(`create_time`, `updated_at`, CURRENT_TIMESTAMP),
    `update_time` = COALESCE(`update_time`, `updated_at`, CURRENT_TIMESTAMP);

ALTER TABLE `system_user_ui_preference`
    MODIFY COLUMN `id` BIGINT NOT NULL COMMENT '主键',
    MODIFY COLUMN `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    MODIFY COLUMN `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    ADD UNIQUE KEY `uk_ui_preference_user` (`user_id`),
    DROP PRIMARY KEY,
    ADD PRIMARY KEY (`id`),
    DROP COLUMN `updated_at`;

ALTER TABLE `system_user_view_template`
    ADD COLUMN `id` BIGINT NULL FIRST,
    ADD COLUMN `creator` BIGINT NULL AFTER `schema_version`,
    ADD COLUMN `create_time` DATETIME NULL AFTER `creator`,
    ADD COLUMN `updater` BIGINT NULL AFTER `create_time`,
    ADD COLUMN `update_time` DATETIME NULL AFTER `updater`;

UPDATE `system_user_view_template`
SET `id` = UUID_SHORT(),
    `creator` = COALESCE(`creator`, `user_id`),
    `updater` = COALESCE(`updater`, `user_id`),
    `create_time` = COALESCE(`create_time`, `updated_at`, CURRENT_TIMESTAMP),
    `update_time` = COALESCE(`update_time`, `updated_at`, CURRENT_TIMESTAMP);

ALTER TABLE `system_user_view_template`
    MODIFY COLUMN `id` BIGINT NOT NULL COMMENT '主键',
    MODIFY COLUMN `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    MODIFY COLUMN `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    ADD UNIQUE KEY `uk_user_view_template_user_page` (`user_id`, `page_key`),
    DROP PRIMARY KEY,
    ADD PRIMARY KEY (`id`),
    DROP COLUMN `updated_at`;

ALTER TABLE `system_notification_target`
    ADD COLUMN `id` BIGINT NULL FIRST,
    ADD COLUMN `creator` BIGINT NULL AFTER `notification_id`,
    ADD COLUMN `create_time` DATETIME NULL AFTER `creator`,
    ADD COLUMN `updater` BIGINT NULL AFTER `create_time`,
    ADD COLUMN `update_time` DATETIME NULL AFTER `updater`;

UPDATE `system_notification_target`
SET `id` = UUID_SHORT(),
    `create_time` = COALESCE(`create_time`, CURRENT_TIMESTAMP),
    `update_time` = COALESCE(`update_time`, CURRENT_TIMESTAMP);

ALTER TABLE `system_notification_target`
    MODIFY COLUMN `id` BIGINT NOT NULL COMMENT '主键',
    MODIFY COLUMN `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    MODIFY COLUMN `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    ADD UNIQUE KEY `uk_system_notification_target_relation`
        (`notification_id`, `target_type`, `target_id`, `mode`),
    DROP PRIMARY KEY,
    ADD PRIMARY KEY (`id`);

ALTER TABLE `system_audit_log`
    ADD COLUMN `creator` BIGINT NULL AFTER `recorded_at`,
    ADD COLUMN `create_time` DATETIME NULL AFTER `creator`,
    ADD COLUMN `updater` BIGINT NULL AFTER `create_time`,
    ADD COLUMN `update_time` DATETIME NULL AFTER `updater`;

UPDATE `system_audit_log`
SET `creator` = COALESCE(`creator`, `user_id`),
    `updater` = COALESCE(`updater`, `user_id`),
    `create_time` = COALESCE(`create_time`, `recorded_at`),
    `update_time` = COALESCE(`update_time`, `recorded_at`);

ALTER TABLE `system_audit_log`
    MODIFY COLUMN `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    MODIFY COLUMN `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间';
