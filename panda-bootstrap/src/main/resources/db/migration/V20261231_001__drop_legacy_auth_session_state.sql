-- Sessions are now managed by Sa-Token; legacy sessions require a new login.
ALTER TABLE `system_users`
    DROP CHECK `chk_system_users_auth_version`,
    DROP COLUMN `auth_version`;

DROP TABLE IF EXISTS `system_user_session`;
