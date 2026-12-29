-- Only backend system identities remain. Existing accounts, roles and log rows are retained.
ALTER TABLE `system_users`
    ADD COLUMN `auth_version` bigint NOT NULL DEFAULT 0 COMMENT '持久化账号认证版本' AFTER `status`,
    ADD CONSTRAINT `chk_system_users_auth_version` CHECK (`auth_version` >= 0);

ALTER TABLE `system_role`
    DROP CHECK `chk_system_role_platform_scope`,
    DROP INDEX `idx_system_role_status_scope_sort`,
    DROP COLUMN `platform_scope`,
    ADD INDEX `idx_system_role_status_sort` (`status`, `sort`);

ALTER TABLE `system_notification`
    DROP CHECK `chk_system_notification_target_login_type`,
    DROP COLUMN `target_login_type`;

-- If test receipts contain both old domains, retain the former backend row (otherwise lowest id).
DELETE redundant FROM `system_user_notification` redundant
JOIN `system_user_notification` preferred
  ON preferred.`user_id` = redundant.`user_id`
 AND preferred.`notification_id` = redundant.`notification_id`
 AND ((preferred.`login_type` = 'admin' AND redundant.`login_type` <> 'admin')
      OR (preferred.`login_type` = redundant.`login_type` AND preferred.`id` < redundant.`id`)
      OR (preferred.`login_type` <> 'admin' AND redundant.`login_type` <> 'admin'
          AND preferred.`id` < redundant.`id`));

-- Add the new user-id-leading key before dropping the FK-supporting old key.
ALTER TABLE `system_user_notification`
    ADD UNIQUE KEY `uk_user_notification_user_notification` (`user_id`, `notification_id`);
ALTER TABLE `system_user_notification`
    DROP INDEX `idx_user_notification_user_login_notification`,
    DROP COLUMN `login_type`;
ALTER TABLE `system_user_notification_orphan_archive` DROP COLUMN `login_type`;

-- One preference document per backend account; do not merge incompatible test documents.
DELETE redundant FROM `system_user_ui_preference` redundant
JOIN `system_user_ui_preference` preferred
  ON preferred.`user_id` = redundant.`user_id`
 AND ((preferred.`app_key` = 'admin' AND redundant.`app_key` <> 'admin')
      OR (preferred.`app_key` <> 'admin' AND redundant.`app_key` <> 'admin'
          AND preferred.`app_key` < redundant.`app_key`));
ALTER TABLE `system_user_ui_preference`
    DROP PRIMARY KEY,
    ADD PRIMARY KEY (`user_id`),
    DROP COLUMN `app_key`;

-- Integer login_type records the authentication METHOD and is deliberately preserved.
ALTER TABLE `system_login_log`
    DROP CHECK `chk_system_login_log_domain`,
    DROP INDEX `idx_system_login_log_domain_user_status`,
    DROP INDEX `idx_system_login_log_domain_time`,
    DROP INDEX `idx_system_login_log_domain_token_fingerprint_status`,
    DROP COLUMN `login_domain`,
    ADD INDEX `idx_system_login_log_user_status` (`user_id`, `login_status`, `logout_time`),
    ADD INDEX `idx_system_login_log_fingerprint_status`
        (`token_fingerprint`, `login_status`, `logout_time`, `login_time`);
ALTER TABLE `system_audit_log`
    DROP CHECK `chk_audit_login_domain`,
    DROP COLUMN `login_domain`;

DELETE item FROM `system_dict_item` item
JOIN `system_dict_type` type ON type.`id` = item.`dict_type_id`
WHERE type.`type_code` IN ('role_platform_scope', 'system_role_platform_scope',
                          'notification_target_login_type');
DELETE FROM `system_dict_type`
WHERE `type_code` IN ('role_platform_scope', 'system_role_platform_scope',
                     'notification_target_login_type');
